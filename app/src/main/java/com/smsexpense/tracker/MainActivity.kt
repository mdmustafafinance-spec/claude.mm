package com.smsexpense.tracker

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smsexpense.tracker.data.Transaction
import com.smsexpense.tracker.ui.components.CategoryEditSheet
import com.smsexpense.tracker.ui.screens.DashboardScreen
import com.smsexpense.tracker.ui.screens.PermissionGate
import com.smsexpense.tracker.ui.theme.SMSExpenseTrackerTheme
import com.smsexpense.tracker.viewmodel.ExpenseViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: ExpenseViewModel by viewModels {
        ExpenseViewModel.Factory((application as ExpenseApp).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SMSExpenseTrackerTheme {
                AppRoot(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(vm: ExpenseViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var selected by remember { mutableStateOf<Transaction?>(null) }

    val permissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasPermission = grants[Manifest.permission.READ_SMS] == true
        if (hasPermission) vm.scanInbox()
    }

    fun requestPermissions() {
        val perms = buildList {
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.RECEIVE_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    // First launch with permission already granted: scan once so data is fresh.
    LaunchedEffect(hasPermission) {
        if (hasPermission) vm.scanInbox()
    }

    val snackbarHost = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    LaunchedEffect(message) {
        message?.let {
            snackbarHost.showSnackbar(it.text)
            vm.consumeMessage()
        }
    }

    val scanning by vm.scanning.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Expense Tracker") },
                actions = {
                    if (hasPermission) {
                        IconButton(onClick = { vm.scanInbox() }, enabled = !scanning) {
                            if (scanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Refresh, contentDescription = "Rescan SMS")
                            }
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) }
    ) { inner ->
        if (hasPermission) {
            DashboardScreen(
                vm = vm,
                onTransactionClick = { selected = it },
                modifier = Modifier.padding(inner)
            )
        } else {
            PermissionGate(
                onRequestPermission = { requestPermissions() },
                modifier = Modifier.padding(inner)
            )
        }
    }

    selected?.let { txn ->
        CategoryEditSheet(
            txn = txn,
            onDismiss = { selected = null },
            onCategorySelected = { category ->
                vm.updateCategory(txn, category)
                selected = null
            }
        )
    }
}
