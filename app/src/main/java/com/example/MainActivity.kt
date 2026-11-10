package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MpesaTransaction
import com.example.ui.BingwaViewModel
import com.example.ui.components.SimulatedBadge
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

enum class BingwaScreen(val title: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard),
    TRANSACTIONS("Transactions", Icons.Default.ReceiptLong),
    SIMULATION("Test Lab", Icons.Default.Science),
    OFFERS("Bundle Offers", Icons.Default.LocalOffer),
    QUICK_DIAL("Quick Dial", Icons.Default.Dialpad),
    AUTOREPLY_SMS("Autoreply SMS", Icons.Default.MarkChatRead),
    SMART_RETRY("Smart Retry", Icons.Default.Replay),
    USSD_SETTINGS("USSD Settings", Icons.Default.Tune),
    REVERSALS("Reversals", Icons.Default.AssignmentReturn),
    ENGAGE_BOT("SMS Engage Bot", Icons.Default.SmartToy),
    CUSTOMERS("Customers", Icons.Default.People),
    AGENT_PROFILE("Agent Profile", Icons.Default.Storefront),
    SMS_MODULE("Bulk SMS", Icons.Default.Sms),
    SETTINGS("System Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: BingwaViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BingwaChapChapTheme {
                BingwaMainApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BingwaMainApp(viewModel: BingwaViewModel) {
    var currentScreen by remember { mutableStateOf(BingwaScreen.DASHBOARD) }
    var selectedTransactionForDetail by remember { mutableStateOf<MpesaTransaction?>(null) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()

    // Handle Android system back button: return to Dashboard if on subscreen
    BackHandler(enabled = currentScreen != BingwaScreen.DASHBOARD) {
        currentScreen = BingwaScreen.DASHBOARD
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                // Drawer Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EmeraldPrimary)
                        .padding(20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, tint = EmeraldPrimary, modifier = Modifier.size(24.dp))
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "BINGWA CHAPCHAP",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Telecom Bundle Automation",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = if (dashboardState.isSimulationMode) "Mode: SIMULATION (Safe)" else "Mode: LIVE (Active USSD)",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Scrollable Navigation Items
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .androidx.compose.foundation.verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    BingwaScreen.values().forEach { screen ->
                        NavigationDrawerItem(
                            icon = { Icon(screen.icon, contentDescription = null) },
                            label = { Text(screen.title, fontWeight = FontWeight.Medium) },
                            selected = currentScreen == screen,
                            onClick = {
                                currentScreen = screen
                                scope.launch { drawerState.close() }
                            },
                            modifier = Modifier
                                .padding(NavigationDrawerItemDefaults.ItemPadding)
                                .testTag("drawer_nav_${screen.name.lowercase()}")
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                Text(
                    text = "BINGWA CHAPCHAP v1.0 • Kenyan Agent Edition",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = currentScreen.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (dashboardState.isSimulationMode) "BINGWA TEST LAB" else "BINGWA CHAPCHAP LIVE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (dashboardState.isSimulationMode) GoldenAccentDark else EmeraldPrimary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("open_navigation_drawer_button")
                        ) {
                            Icon(Icons.Default.Menu, contentDescription = "Menu")
                        }
                    },
                    actions = {
                        if (dashboardState.isSimulationMode) {
                            SimulatedBadge(modifier = Modifier.padding(end = 8.dp))
                        }
                        IconButton(
                            onClick = { currentScreen = BingwaScreen.SETTINGS },
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                NavigationBar {
                    val primaryTabs = listOf(
                        BingwaScreen.DASHBOARD,
                        BingwaScreen.TRANSACTIONS,
                        BingwaScreen.SIMULATION,
                        BingwaScreen.OFFERS
                    )

                    primaryTabs.forEach { screen ->
                        NavigationBarItem(
                            icon = { Icon(screen.icon, contentDescription = screen.title) },
                            label = { Text(screen.title, fontSize = 11.sp) },
                            selected = currentScreen == screen,
                            onClick = { currentScreen = screen },
                            modifier = Modifier.testTag("bottom_nav_${screen.name.lowercase()}")
                        )
                    }

                    // More Tab
                    val isMoreSelected = currentScreen !in primaryTabs
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "More") },
                        label = { Text("More", fontSize = 11.sp) },
                        selected = isMoreSelected,
                        onClick = { scope.launch { drawerState.open() } },
                        modifier = Modifier.testTag("bottom_nav_more")
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .widthIn(max = 600.dp)
                    .then(Modifier.wrapContentWidth(Alignment.CenterHorizontally))
            ) {
                when (currentScreen) {
                    BingwaScreen.DASHBOARD -> DashboardScreen(
                        viewModel = viewModel,
                        onNavigateToSimulation = { currentScreen = BingwaScreen.SIMULATION },
                        onNavigateToTransactions = { currentScreen = BingwaScreen.TRANSACTIONS },
                        onNavigateToOffers = { currentScreen = BingwaScreen.OFFERS },
                        onNavigateToQuickDial = { currentScreen = BingwaScreen.QUICK_DIAL },
                        onSelectTransaction = { tx ->
                            selectedTransactionForDetail = tx
                            currentScreen = BingwaScreen.TRANSACTIONS
                        }
                    )
                    BingwaScreen.TRANSACTIONS -> TransactionsScreen(
                        viewModel = viewModel,
                        selectedTransactionForDetail = selectedTransactionForDetail,
                        onClearSelectedTransaction = { selectedTransactionForDetail = null }
                    )
                    BingwaScreen.SIMULATION -> SimulationScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.OFFERS -> OffersScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.QUICK_DIAL -> QuickDialScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.AUTOREPLY_SMS -> AutoreplySmsScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.SMART_RETRY -> SmartRetryScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.USSD_SETTINGS -> UssdSettingsScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.REVERSALS -> ReversalsScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.ENGAGE_BOT -> SmsEngageBotScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.CUSTOMERS -> CustomersScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.AGENT_PROFILE -> AgentProfileScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.SMS_MODULE -> SmsModuleScreen(
                        viewModel = viewModel
                    )
                    BingwaScreen.SETTINGS -> SettingsAndPermissionsScreen(
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}
