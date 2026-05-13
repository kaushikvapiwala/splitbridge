package com.splitbridge.di

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.splitbridge.adapters.ml.CategorizerPortAdapter
import com.splitbridge.adapters.splitwise.SplitwisePortAdapter
import com.splitbridge.adapters.ynab.YnabPortAdapter
import com.splitbridge.auth.OAuthManager
import com.splitbridge.auth.OAuthTokenApi
import com.splitbridge.core.AppJson
import com.splitbridge.data.AppDatabase
import com.splitbridge.data.ProcessedLinkDao
import com.splitbridge.data.SettingsStore
import com.splitbridge.data.TrainingExampleDao
import com.splitbridge.data.splitwise.SplitwiseApi
import com.splitbridge.data.splitwise.SplitwiseRepository
import com.splitbridge.data.ynab.YnabApi
import com.splitbridge.data.ynab.YnabRepository
import com.splitbridge.domain.Categorizer
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.ClockPort
import com.splitbridge.domain.port.RuleStorePort
import com.splitbridge.domain.port.SplitwisePort
import com.splitbridge.domain.port.YnabPort
import com.splitbridge.domain.usecase.BuildReviewProposalUseCase
import com.splitbridge.ml.CompositeCategorizer
import com.splitbridge.ml.HeuristicCategorizer
import com.splitbridge.ml.MlKitPromptCategorizer
import com.splitbridge.ui.AppViewModel
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.serialization.ExperimentalSerializationApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
object AppGraphModule {
  @Provides
  @Singleton
  fun provideSettingsStore(
    @ApplicationContext context: Context,
  ): SettingsStore = SettingsStore(context)

  @Provides
  @Singleton
  fun provideAppDatabase(
    @ApplicationContext context: Context,
  ): AppDatabase = AppDatabase.create(context)

  @Provides
  fun provideProcessedLinkDao(
    db: AppDatabase,
  ): ProcessedLinkDao = db.processedLinkDao()

  @Provides
  fun provideTrainingExampleDao(
    db: AppDatabase,
  ): TrainingExampleDao = db.trainingExampleDao()

  @Provides
  @Singleton
  fun provideOkHttpClient(): OkHttpClient {
    val logging = HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }
    return OkHttpClient.Builder().addInterceptor(logging).build()
  }

  @OptIn(ExperimentalSerializationApi::class)
  @Provides
  @Singleton
  @Named("ynab-retrofit")
  fun provideYnabRetrofit(
    okHttpClient: OkHttpClient,
  ): Retrofit =
    Retrofit.Builder()
      .baseUrl("https://api.ynab.com/v1/")
      .client(okHttpClient)
      .addConverterFactory(AppJson.asConverterFactory("application/json".toMediaType()))
      .build()

  @OptIn(ExperimentalSerializationApi::class)
  @Provides
  @Singleton
  @Named("splitwise-retrofit")
  fun provideSplitwiseRetrofit(
    okHttpClient: OkHttpClient,
  ): Retrofit =
    Retrofit.Builder()
      .baseUrl("https://secure.splitwise.com/api/v3.0/")
      .client(okHttpClient)
      .addConverterFactory(AppJson.asConverterFactory("application/json".toMediaType()))
      .build()

  @OptIn(ExperimentalSerializationApi::class)
  @Provides
  @Singleton
  @Named("oauth-retrofit")
  fun provideOAuthRetrofit(
    okHttpClient: OkHttpClient,
  ): Retrofit =
    Retrofit.Builder()
      .baseUrl("https://api.ynab.com/")
      .client(okHttpClient)
      .addConverterFactory(AppJson.asConverterFactory("application/json".toMediaType()))
      .build()

  @Provides
  @Singleton
  fun provideYnabApi(
    @Named("ynab-retrofit") retrofit: Retrofit,
  ): YnabApi = retrofit.create(YnabApi::class.java)

  @Provides
  @Singleton
  fun provideSplitwiseApi(
    @Named("splitwise-retrofit") retrofit: Retrofit,
  ): SplitwiseApi = retrofit.create(SplitwiseApi::class.java)

  @Provides
  @Singleton
  fun provideOAuthTokenApi(
    @Named("oauth-retrofit") retrofit: Retrofit,
  ): OAuthTokenApi = retrofit.create(OAuthTokenApi::class.java)

  @Provides
  @Singleton
  fun provideOAuthManager(
    settingsStore: SettingsStore,
    tokenApi: OAuthTokenApi,
  ): OAuthManager = OAuthManager(settingsStore, tokenApi)

  @Provides
  @Singleton
  fun provideYnabRepository(
    api: YnabApi,
    settingsStore: SettingsStore,
  ): YnabRepository = YnabRepository(api, settingsStore)

  @Provides
  @Singleton
  fun provideSplitwiseRepository(
    api: SplitwiseApi,
    settingsStore: SettingsStore,
  ): SplitwiseRepository = SplitwiseRepository(api, settingsStore)

  @Provides
  @Singleton
  fun provideCategorizer(
    @ApplicationContext context: Context,
    trainingExampleDao: TrainingExampleDao,
  ): Categorizer =
    CompositeCategorizer(
      primary = MlKitPromptCategorizer(context, trainingExampleDao),
      fallback = HeuristicCategorizer(trainingExampleDao),
    )

  @Provides
  @Singleton
  fun provideYnabPort(
    repository: YnabRepository,
  ): YnabPort = YnabPortAdapter(repository)

  @Provides
  @Singleton
  fun provideSplitwisePort(
    repository: SplitwiseRepository,
  ): SplitwisePort = SplitwisePortAdapter(repository)

  @Provides
  @Singleton
  fun provideCategorizerPort(
    categorizer: Categorizer,
  ): CategorizerPort = CategorizerPortAdapter(categorizer)

  @Provides
  @Singleton
  fun provideRuleStorePort(): RuleStorePort = NoopRuleStorePort()

  @Provides
  @Singleton
  fun provideClockPort(): ClockPort = SystemClockPort()

  @Provides
  @Singleton
  fun provideBuildReviewProposalUseCase(
    ynabPort: YnabPort,
    categorizerPort: CategorizerPort,
    ruleStorePort: RuleStorePort,
  ): BuildReviewProposalUseCase =
    BuildReviewProposalUseCase(
      ynabPort = ynabPort,
      categorizerPort = categorizerPort,
      ruleStorePort = ruleStorePort,
    )

  @Provides
  fun provideAppViewModelDependencies(
    ynabPort: YnabPort,
    buildReviewProposalUseCase: BuildReviewProposalUseCase,
    settingsStore: SettingsStore,
    processedLinkDao: ProcessedLinkDao,
    trainingExampleDao: TrainingExampleDao,
    clockPort: ClockPort,
  ): AppViewModel.Dependencies =
    AppViewModel.Dependencies(
      ynabPort = ynabPort,
      buildReviewProposal = { request -> buildReviewProposalUseCase(request) },
      currentBudgetIdProvider = { settingsStore.ynabBudgetId.firstOrNull() },
      auditStream = processedLinkDao.latest(),
      trainingExampleSaver = { example -> trainingExampleDao.insert(example) },
      clock = { clockPort.nowEpochMillis() },
    )
}

private class NoopRuleStorePort : RuleStorePort {
  override suspend fun upsertRule(ruleText: String) = Unit

  override suspend fun findPayeeRule(payee: String): SplitProposal? = null
}

private class SystemClockPort : ClockPort {
  override fun nowEpochMillis(): Long = System.currentTimeMillis()
}
