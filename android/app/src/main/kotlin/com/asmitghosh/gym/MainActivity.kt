package com.asmitghosh.gym

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.asmitghosh.gym.auth.BootstrapViewModel
import com.asmitghosh.gym.auth.SessionBootstrapper
import com.asmitghosh.gym.auth.SupabaseAuthGateway
import com.asmitghosh.gym.coach.createSupabaseCoachService
import com.asmitghosh.gym.data.SupabaseClientProvider
import com.asmitghosh.gym.data.createSupabaseGymRepository
import com.asmitghosh.gym.data.createSupabaseFoodSearchService
import com.asmitghosh.gym.parselog.LogEntryViewModel
import com.asmitghosh.gym.parselog.createSupabaseParseLogService
import com.asmitghosh.gym.parselog.createSupabaseParsedLogRepository
import com.asmitghosh.gym.profile.AssetProfileCatalogProvider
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
                    val profileCatalog = remember {
                        AssetProfileCatalogProvider(applicationContext).load()
                    }
                    val bootstrapViewModel: BootstrapViewModel = viewModel {
                        BootstrapViewModel(
                            SessionBootstrapper(
                                authGateway = SupabaseAuthGateway(SupabaseClientProvider.client),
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
                            saveEnrichedWorkout = gymRepository::saveEnrichedWorkout,
                            foodSearchService = createSupabaseFoodSearchService(
                                SupabaseClientProvider.client,
                            ),
                            initialDate = LocalDate.now().toString(),
                        )
                    }
                    val appViewModel: AppViewModel = viewModel {
                        AppViewModel(
                            repository = gymRepository,
                            coachService = createSupabaseCoachService(SupabaseClientProvider.client),
                        )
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
                        profileCatalog = profileCatalog,
                    )
                }
            }
        }
    }
}
