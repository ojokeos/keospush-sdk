## Initialize SDK library

```kt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import co.keos.sdk.push.config.Config
import co.keos.sdk.push.KeosPush

data class Task(val name: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize KeosPush SDK
        val config = Config(
            serverUrl = "http://192.168.0.149",
            apiKey = "tk_7at1ovtviwmhzm8tl271ovtkrrkq4",
            defaultTopic = "general",
            clientUserId = "a609ca7f-bc4c-4874-892f-6d4eb4e69582",
            userExternalId = "a609ca7f-bc4c-4874-892f-6d4eb4e69582",
            defaultNotificationTitle = "Keos Push Notification",
            defaultSmallIconResId = R.drawable.banologo
        )
        KeosPush.initialize(applicationContext, config)
        enableEdgeToEdge()
        setContent {
            ....
```

## Enable Device subscription

```kt

@Composable
fun NotificationPermissionWrapper(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var showPermissionRationale by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            coroutineScope.launch(Dispatchers.IO) {
                try {
                    val kp = KeosPush.getInstance()
                    kp.subscribe()
                    println("[USER TOKEN SUCCESSFULLY] REGISTERED")
                } catch (e: Exception) {
                    println("[USER TOKEN REGISTRATION FAILED: ${e.message}]")
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Permission already granted - initialize
                    coroutineScope.launch(Dispatchers.IO) {
                        try {
                            val kp = KeosPush.getInstance()
                            kp.subscribe()
                        } catch (e: Exception) {
                            println("[KEOSPUSH INITIALIZATION FAILED: ${e.message}]")
                        }
                    }
                }
                (context as ComponentActivity).shouldShowRequestPermissionRationale(
                    Manifest.permission.POST_NOTIFICATIONS
                ) -> {
                    showPermissionRationale = true
                }
                else -> {
                    notificationPermissionLauncher.launch(
                        Manifest.permission.POST_NOTIFICATIONS
                    )
                }
            }
            ...
```
