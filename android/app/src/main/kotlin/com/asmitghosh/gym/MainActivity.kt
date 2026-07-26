package com.asmitghosh.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asmitghosh.gym.auth.AccountCredentials
import com.asmitghosh.gym.auth.BootstrapViewModel
import com.asmitghosh.gym.auth.SessionBootstrapper
import com.asmitghosh.gym.auth.SupabaseAuthGateway
import com.asmitghosh.gym.data.SupabaseClientProvider
import com.asmitghosh.gym.data.createSupabaseGymRepository
import com.asmitghosh.gym.parselog.LogEntryViewModel
import com.asmitghosh.gym.parselog.createSupabaseParseLogService
import com.asmitghosh.gym.parselog.createSupabaseParsedLogRepository
import com.asmitghosh.gym.ui.theme.GymTheme
import com.asmitghosh.gym.health.AndroidHealthGateway
import com.asmitghosh.gym.health.HealthConnectViewModel
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GymTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val gymRepository = createSupabaseGymRepository(SupabaseClientProvider.client)
                    val bootstrapViewModel: BootstrapViewModel = viewModel {
                        BootstrapViewModel(
                            SessionBootstrapper(
                                authGateway = SupabaseAuthGateway(SupabaseClientProvider.client),
                                credentials = AccountCredentials(
                                    email = BuildConfig.SUPABASE_EMAIL,
                                    password = BuildConfig.SUPABASE_PASSWORD,
                                ),
                            ),
                        )
                    }
                    val logEntryViewModel: LogEntryViewModel = viewModel {
                        LogEntryViewModel(
                            parseLogService = createSupabaseParseLogService(
                                SupabaseClientProvider.client,
                            ),
                            parsedLogRepository = createSupabaseParsedLogRepository(
                                SupabaseClientProvider.client,
                            ),
                            updateLog = gymRepository::updateLog,
                            initialDate = LocalDate.now().toString(),
                        )
                    }
                    val appViewModel: AppViewModel = viewModel {
                        AppViewModel(gymRepository)
                    }
                    val healthConnectViewModel: HealthConnectViewModel = viewModel {
                        HealthConnectViewModel(
                            gateway = AndroidHealthGateway(applicationContext),
                            importActivities = gymRepository::importHealthActivities,
                            onImported = appViewModel::refresh,
                        )
                    }
                    GymNavHost(
                        bootstrapViewModel = bootstrapViewModel,
                        logEntryViewModel = logEntryViewModel,
                        appViewModel = appViewModel,
                        healthConnectViewModel = healthConnectViewModel,
                    )
                }
            }
        }
    }
}
