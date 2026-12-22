package com.arduinobeach.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class AppRoute {
    AUTH,
    DASHBOARD,
    CONNECTION
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val storage = StorageManager(this)
        val client = DeviceClient()
        val soundManager = SoundAlertManager(this).apply {
            enabled = storage.isSoundEnabled()
        }

        setContent {
            MaterialTheme {
                var currentUser by remember { mutableStateOf<OperatorUser?>(null) }
                var currentRoute by remember { mutableStateOf(AppRoute.AUTH) }

                var connMode by remember { mutableStateOf(ConnectionMode.WIFI) }
                var ipInput by remember { mutableStateOf(client.wifiIp) }
                var pinInput by remember { mutableStateOf(client.btPin) }
                var isConnected by remember { mutableStateOf(false) }
                var soundEnabled by remember { mutableStateOf(storage.isSoundEnabled()) }

                when {
                    currentUser == null -> {
                        AuthScreen(storage, soundManager) { user ->
                            currentUser = user
                            currentRoute = AppRoute.DASHBOARD
                            soundManager.playCommandSuccess()
                            storage.addLog(user, "APP", "LOGIN", "Accesso operatore", DeviceStatus())
                        }
                    }

                    currentRoute == AppRoute.CONNECTION -> {
                        ConnectionScreen(
                            user = currentUser!!,
                            storage = storage,
                            client = client,
                            soundManager = soundManager,
                            connMode = connMode,
                            onConnModeChange = { connMode = it },
                            ipInput = ipInput,
                            onIpChange = { ipInput = it },
                            pinInput = pinInput,
                            onPinChange = { pinInput = it },
                            soundEnabled = soundEnabled,
                            onSoundEnabledChange = { enabled ->
                                soundEnabled = enabled
                                soundManager.enabled = enabled
                                storage.setSoundEnabled(enabled)
                                if (enabled) soundManager.playCommandSuccess()
                            },
                            onConnected = { connected -> isConnected = connected },
                            onBack = { currentRoute = AppRoute.DASHBOARD }
                        )
                    }

                    else -> {
                        ControlDashboard(
                            user = currentUser!!,
                            storage = storage,
                            client = client,
                            soundManager = soundManager,
                            connMode = connMode,
                            ipInput = ipInput,
                            pinInput = pinInput,
                            isConnected = isConnected,
                            soundEnabled = soundEnabled,
                            onSoundEnabledChange = { enabled ->
                                soundEnabled = enabled
                                soundManager.enabled = enabled
                                storage.setSoundEnabled(enabled)
                                if (enabled) soundManager.playCommandSuccess()
                            },
                            onConnectionChanged = { isConnected = it },
                            onOpenConnectionMenu = { currentRoute = AppRoute.CONNECTION },
                            onLogout = {
                                storage.addLog(currentUser!!, "APP", "LOGOUT", "Uscita operatore", DeviceStatus())
                                isConnected = false
                                currentUser = null
                                currentRoute = AppRoute.AUTH
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionScreen(
    user: OperatorUser,
    storage: StorageManager,
    client: DeviceClient,
    soundManager: SoundAlertManager,
    connMode: ConnectionMode,
    onConnModeChange: (ConnectionMode) -> Unit,
    ipInput: String,
    onIpChange: (String) -> Unit,
    pinInput: String,
    onPinChange: (String) -> Unit,
    soundEnabled: Boolean,
    onSoundEnabledChange: (Boolean) -> Unit,
    onConnected: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var statusMessage by remember { mutableStateOf("Scegli Wi-Fi o Bluetooth e avvia la ricerca.") }
    var isSearching by remember { mutableStateOf(false) }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        statusMessage = if (granted) {
            "Permessi Bluetooth concessi. Puoi connetterti."
        } else {
            "Permessi Bluetooth negati: impossibile cercare la centralina BT."
        }
    }

    fun requestBtPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Connessione Centralina", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Operatore: ${user.name}", style = MaterialTheme.typography.bodyMedium)
            }
            OutlinedButton(onClick = onBack) { Text("Dashboard") }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Avvisi Sonori", fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Suoni e vibrazione")
                    Switch(checked = soundEnabled, onCheckedChange = onSoundEnabledChange)
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Modalità di ricerca e collegamento", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = connMode == ConnectionMode.WIFI,
                        onClick = { onConnModeChange(ConnectionMode.WIFI) },
                        label = { Text("Wi-Fi") }
                    )
                    FilterChip(
                        selected = connMode == ConnectionMode.BLUETOOTH,
                        onClick = {
                            onConnModeChange(ConnectionMode.BLUETOOTH)
                            requestBtPermissionsIfNeeded()
                        },
                        label = { Text("Bluetooth") }
                    )
                }

                if (connMode == ConnectionMode.WIFI) {
                    OutlinedTextField(
                        value = ipInput,
                        onValueChange = onIpChange,
                        label = { Text("Indirizzo IP centralina (es. 192.168.4.1)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        enabled = !isSearching,
                        onClick = {
                            scope.launch {
                                isSearching = true
                                client.mode = ConnectionMode.WIFI
                                client.wifiIp = ipInput.trim()
                                val res = client.sendCommand(mapOf("cmd" to "status"))
                                isSearching = false
                                onConnected(res.ok)
                                if (res.ok) {
                                    soundManager.playCommandSuccess()
                                    statusMessage = "Centralina trovata su ${client.wifiIp} (${res.state})"
                                    storage.addLog(user, "WIFI", "RICERCA_OK", statusMessage, res)
                                } else {
                                    soundManager.playError()
                                    statusMessage = res.error ?: "Centralina non raggiungibile su ${client.wifiIp}"
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isSearching) "Ricerca Wi-Fi..." else "Cerca e Collega Wi-Fi")
                    }
                } else {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = onPinChange,
                        label = { Text("PIN Bluetooth") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { requestBtPermissionsIfNeeded() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Permessi BT") }
                        Button(
                            enabled = !isSearching,
                            onClick = {
                                scope.launch {
                                    isSearching = true
                                    client.mode = ConnectionMode.BLUETOOTH
                                    client.btPin = pinInput.trim()
                                    val ok = client.connectBluetooth()
                                    isSearching = false
                                    onConnected(ok)
                                    if (ok) {
                                        soundManager.playCommandSuccess()
                                        statusMessage = "Bluetooth connesso"
                                    } else {
                                        soundManager.playError()
                                        statusMessage = "Errore connessione Bluetooth"
                                    }
                                    storage.addLog(user, "BLUETOOTH", "CONNESSIONE_BT", statusMessage, DeviceStatus())
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isSearching) "Connessione..." else "Connetti BT") }
                    }
                }

                Text(statusMessage, style = MaterialTheme.typography.bodyMedium)
            }
        }

        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("Torna alla Dashboard")
        }
    }
}

@Composable
fun AuthScreen(
    storage: StorageManager,
    soundManager: SoundAlertManager,
    onAuthenticated: (OperatorUser) -> Unit
) {
    var isRegister by remember { mutableStateOf(storage.getUsers().isEmpty()) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Arduino Beach", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            if (isRegister) "Registrazione Operatore Obbligatoria" else "Accesso Operatore",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(16.dp))

        if (isRegister) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome e Cognome Operatore (Obbligatorio)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password (min 4 caratteri)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        errorMsg?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                if (isRegister) {
                    val user = storage.registerUser(name, email, password)
                    if (user != null) onAuthenticated(user)
                    else {
                        soundManager.playError()
                        errorMsg = "Compila tutti i campi o email già registrata."
                    }
                } else {
                    val user = storage.login(email, password)
                    if (user != null) onAuthenticated(user)
                    else {
                        soundManager.playError()
                        errorMsg = "Credenziali non valide."
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isRegister) "Registra ed Entra" else "Accedi")
        }

        TextButton(onClick = { isRegister = !isRegister; errorMsg = null }) {
            Text(if (isRegister) "Hai già un account? Accedi" else "Nuovo operatore? Registrati")
        }
    }
}

@Composable
fun ControlDashboard(
    user: OperatorUser,
    storage: StorageManager,
    client: DeviceClient,
    soundManager: SoundAlertManager,
    connMode: ConnectionMode,
    ipInput: String,
    pinInput: String,
    isConnected: Boolean,
    soundEnabled: Boolean,
    onSoundEnabledChange: (Boolean) -> Unit,
    onConnectionChanged: (Boolean) -> Unit,
    onOpenConnectionMenu: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(DeviceStatus()) }
    var feedback by remember { mutableStateOf("") }
    var isExporting by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var lastAlertedState by remember { mutableStateOf("") }
    var windWarningPlayed by remember { mutableStateOf(false) }

    var threshold by remember { mutableStateOf("20.0") }
    var windFactor by remember { mutableStateOf("2.4") }
    var cycle by remember { mutableStateOf("15") }
    var maxOpen by remember { mutableStateOf("30") }
    var daily by remember { mutableStateOf("240") }
    var fromMin by remember { mutableStateOf("0") }
    var toMin by remember { mutableStateOf("0") }
    var firstDay by remember { mutableStateOf("101") }
    var lastDay by remember { mutableStateOf("1231") }
    var automatic by remember { mutableStateOf(true) }
    var initializedFields by remember { mutableStateOf(false) }

    var hotelSsid by remember { mutableStateOf("") }
    var hotelPass by remember { mutableStateOf("") }

    var presetName by remember { mutableStateOf("") }
    var presets by remember { mutableStateOf(storage.getPresets()) }

    fun syncFieldsFromConfig(c: DeviceConfig) {
        threshold = c.threshold.toString()
        windFactor = c.windFactor.toString()
        cycle = c.cycle.toString()
        maxOpen = c.maxOpen.toString()
        daily = c.daily.toString()
        fromMin = c.from.toString()
        toMin = c.to.toString()
        firstDay = c.first.toString()
        lastDay = c.last.toString()
        automatic = c.automatic
    }

    fun evaluateSoundAlerts(newStatus: DeviceStatus) {
        if (!newStatus.ok) return
        if (newStatus.state == "ALLARME" && lastAlertedState != "ALLARME") {
            soundManager.playAlarmAlert()
        } else if (newStatus.state == "Irrigazione" && lastAlertedState != "Irrigazione") {
            soundManager.playIrrigationStarted()
        }
        lastAlertedState = newStatus.state

        if (newStatus.wind > newStatus.config.threshold && !windWarningPlayed) {
            soundManager.playWindWarning()
            windWarningPlayed = true
        } else if (newStatus.wind <= newStatus.config.threshold) {
            windWarningPlayed = false
        }
    }

    fun executeAction(actionName: String, details: String, payload: Map<String, Any>) {
        if (user.name.isBlank()) {
            soundManager.playError()
            feedback = "BLOCCATO: Nome operatore mancante."
            return
        }
        scope.launch {
            client.mode = connMode
            client.wifiIp = ipInput.trim()
            client.btPin = pinInput.trim()
            val res = client.sendCommand(payload)
            status = res
            onConnectionChanged(res.ok)
            evaluateSoundAlerts(res)
            if (res.ok && !initializedFields) {
                syncFieldsFromConfig(res.config)
                initializedFields = true
            }
            if (res.error != null || !res.ok) soundManager.playError() else soundManager.playCommandSuccess()
            feedback = res.error ?: "Comando '$actionName' eseguito da ${user.name}"
            storage.addLog(user, connMode.name, actionName, details, res)
        }
    }

    fun syncClockNow() {
        val epoch = System.currentTimeMillis() / 1000L
        executeAction(
            "SINCRONIZZA_ORA",
            "Impostato epoch $epoch",
            mapOf("cmd" to "time", "epoch" to epoch)
        )
    }

    fun triggerExportExcel() {
        if (isExporting) return
        scope.launch {
            isExporting = true
            client.mode = connMode
            client.wifiIp = ipInput.trim()
            val evCsv = if (connMode == ConnectionMode.WIFI) client.downloadCsv("eventi.csv") else ""
            val ggCsv = if (connMode == ConnectionMode.WIFI) client.downloadCsv("giorni.csv") else ""
            storage.addLog(user, connMode.name, "EXPORT_EXCEL", "Generato report Excel completo", status)
            val file = ExcelExporter.generateExcel(context, storage.getLogs(), evCsv, ggCsv)
            isExporting = false
            soundManager.playCommandSuccess()
            ExcelExporter.shareOrPrintExcel(context, file)
        }
    }

    LaunchedEffect(isConnected, connMode, ipInput, pinInput) {
        if (!isConnected) return@LaunchedEffect
        while (true) {
            client.mode = connMode
            client.wifiIp = ipInput.trim()
            client.btPin = pinInput.trim()
            val res = client.sendCommand(mapOf("cmd" to "status"))
            status = res
            onConnectionChanged(res.ok)
            evaluateSoundAlerts(res)
            if (res.ok && !initializedFields) {
                syncFieldsFromConfig(res.config)
                initializedFields = true
            }
            delay(3000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Arduino Beach", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Operatore: ${user.name}", style = MaterialTheme.typography.bodyMedium)
            }

            Box {
                OutlinedButton(onClick = { menuExpanded = true }) {
                    Text(if (isConnected) "Menu • OK" else "Menu")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Connessione centralina (Wi-Fi / BT)") },
                        onClick = {
                            menuExpanded = false
                            onOpenConnectionMenu()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Sincronizza ora -> Centralina") },
                        onClick = {
                            menuExpanded = false
                            syncClockNow()
                        }
                    )
                    DropdownMenuItem(
                        enabled = !isExporting,
                        text = {
                            Text(if (isExporting) "Export in corso..." else "Esporta / Condividi report (.csv)")
                        },
                        onClick = {
                            menuExpanded = false
                            triggerExportExcel()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (soundEnabled) "Disattiva avvisi sonori" else "Attiva avvisi sonori") },
                        onClick = {
                            val next = !soundEnabled
                            onSoundEnabledChange(next)
                            menuExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Esci") },
                        onClick = {
                            menuExpanded = false
                            onLogout()
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    text = if (isConnected) {
                        "Collegato via ${connMode.name} (${if (connMode == ConnectionMode.WIFI) ipInput else "BT"})"
                    } else {
                        "Centralina non collegata — apri il menu Connessione"
                    },
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Stato: ${status.state} (${status.seconds}s)",
                    fontWeight = FontWeight.Bold,
                    color = if (status.state == "ALLARME") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text("Motivo: ${status.reason ?: "Pronto"} | Orologio: ${if (status.clockOK) "OK" else "NON AFFIDABILE"}")
                Text("Vento: %.1f km/h | Raffica: %.1f km/h".format(status.wind, status.gust))
                Text("Irrigazione oggi: %.1f min".format(status.minutesToday))
                if (feedback.isNotEmpty()) {
                    Text(feedback, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        executeAction("AVVIO_MANUALE", "Apertura valvola manuale", mapOf("cmd" to "start"))
                    }) { Text("Avvia") }

                    Button(onClick = {
                        executeAction("ARRESTO_MANUALE", "Chiusura valvola manuale", mapOf("cmd" to "stop"))
                    }) { Text("Ferma") }

                    OutlinedButton(onClick = {
                        executeAction("CANCELLA_ALLARME", "Reset stato allarme", mapOf("cmd" to "clear"))
                    }) { Text("Reset Allarme") }
                }

                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { syncClockNow() },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Sincronizza Ora Smartphone -> Centralina") }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Parametri Operativi Centralina", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Modalità Automatica", modifier = Modifier.weight(1f))
                    Switch(checked = automatic, onCheckedChange = { automatic = it })
                }
                OutlinedTextField(value = threshold, onValueChange = { threshold = it }, label = { Text("Soglia vento (km/h)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = windFactor, onValueChange = { windFactor = it }, label = { Text("Fattore anemometro (km/h per imp/s)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cycle, onValueChange = { cycle = it }, label = { Text("Durata ciclo (minuti)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maxOpen, onValueChange = { maxOpen = it }, label = { Text("Massima apertura (min, max 30)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = daily, onValueChange = { daily = it }, label = { Text("Limite giornaliero (min, 0=nessuno)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fromMin, onValueChange = { fromMin = it }, label = { Text("Inizio fascia (minuti da 00:00)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = toMin, onValueChange = { toMin = it }, label = { Text("Fine fascia (minuti da 00:00)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = firstDay, onValueChange = { firstDay = it }, label = { Text("Primo giorno stagione (MMGG es. 601)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lastDay, onValueChange = { lastDay = it }, label = { Text("Ultimo giorno stagione (MMGG es. 930)") }, modifier = Modifier.fillMaxWidth())

                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val payload = mapOf(
                            "cmd" to "config",
                            "threshold" to (threshold.toFloatOrNull() ?: 20f),
                            "windFactor" to (windFactor.toFloatOrNull() ?: 2.4f),
                            "cycle" to (cycle.toIntOrNull() ?: 15),
                            "maxOpen" to (maxOpen.toIntOrNull() ?: 30),
                            "daily" to (daily.toIntOrNull() ?: 240),
                            "from" to (fromMin.toIntOrNull() ?: 0),
                            "to" to (toMin.toIntOrNull() ?: 0),
                            "first" to (firstDay.toIntOrNull() ?: 101),
                            "last" to (lastDay.toIntOrNull() ?: 1231),
                            "automatic" to automatic
                        )
                        executeAction(
                            "MODIFICA_CONFIGURAZIONE",
                            "Soglia=$threshold, Ciclo=$cycle, Max=$maxOpen, Daily=$daily, Auto=$automatic",
                            payload
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Invia Configurazione alla Centralina") }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Profili Configurazione Salvati", fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = presetName,
                        onValueChange = { presetName = it },
                        label = { Text("Nome profilo (es. Vento Forte)") },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        if (presetName.isNotBlank()) {
                            val cfg = DeviceConfig(
                                threshold = threshold.toFloatOrNull() ?: 20f,
                                windFactor = windFactor.toFloatOrNull() ?: 2.4f,
                                cycle = cycle.toIntOrNull() ?: 15,
                                maxOpen = maxOpen.toIntOrNull() ?: 30,
                                daily = daily.toIntOrNull() ?: 240,
                                from = fromMin.toIntOrNull() ?: 0,
                                to = toMin.toIntOrNull() ?: 0,
                                first = firstDay.toIntOrNull() ?: 101,
                                last = lastDay.toIntOrNull() ?: 1231,
                                automatic = automatic
                            )
                            storage.savePreset(presetName, user, cfg)
                            presets = storage.getPresets()
                            soundManager.playCommandSuccess()
                            storage.addLog(user, "APP", "SALVA_PRESET", "Salvato profilo: $presetName", status)
                            feedback = "Profilo '$presetName' salvato"
                            presetName = ""
                        }
                    }) { Text("Salva") }
                }

                presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${preset.presetName} (di ${preset.createdBy})")
                        OutlinedButton(onClick = {
                            syncFieldsFromConfig(preset.config)
                            soundManager.playCommandSuccess()
                            storage.addLog(user, "APP", "CARICA_PRESET", "Caricato profilo: ${preset.presetName}", status)
                            feedback = "Profilo '${preset.presetName}' caricato nei campi (premi Invia per applicare)"
                        }) { Text("Carica") }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Rete Wi-Fi Stabilimento", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = hotelSsid, onValueChange = { hotelSsid = it }, label = { Text("Nome Rete (SSID)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = hotelPass, onValueChange = { hotelPass = it }, label = { Text("Password Wi-Fi") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        executeAction(
                            "CONFIGURA_WIFI",
                            "Impostato SSID: $hotelSsid",
                            mapOf("cmd" to "wifi", "ssid" to hotelSsid, "password" to hotelPass)
                        )
                        hotelPass = ""
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Salva Wi-Fi su Centralina") }
            }
        }

        Spacer(Modifier.height(12.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Registro Completo & Export Excel", fontWeight = FontWeight.Bold)
                Text("Accessi/modifiche su app: ${storage.getLogs().size}")
                Text("Esporta in CSV (UTF-8, separatore ';') compatibile con Excel", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !isExporting,
                    onClick = { triggerExportExcel() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isExporting) "Scaricamento dati e creazione report..." else "Esporta, Condividi o Stampa Report (.csv)")
                }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}
