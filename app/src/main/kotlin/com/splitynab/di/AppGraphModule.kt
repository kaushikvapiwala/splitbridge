package com.splitynab.di

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.splitynab.adapters.ml.CategorizerPortAdapter
import com.splitynab.adapters.splitwise.SplitwisePortAdapter
import com.splitynab.adapters.ynab.YnabPortAdapter
import com.splitynab.core.AppJson
import com.splitynab.data.AppDatabase
import com.splitynab.data.ProcessedLinkDao
import com.splitynab.data.SettingsStore
import com.splitynab.data.TrainingExampleDao
import com.splitynab.data.splitwise.SplitwiseApi
import com.splitynab.data.splitwise.SplitwiseRepository
import com.splitynab.data.ynab.YnabApi
import com.splitynab.data.ynab.YnabRepository
import com.splitynab.domain.Categorizer
import com.splitynab.domain.model.SplitProposal
import com.splitynab.domain.port.CategorizerPort
import com.splitynab.domain.port.ClockPort
import com.splitynab.domain.port.RuleStorePort
import com.splitynab.domain.port.SplitwisePort
import com.splitynab.domain.port.YnabPort
import com.splitynab.domain.usecase.BuildReviewProposalUseCase
import com.splitynab.ml.CompositeCategorizer
import com.splitynab.ml.HeuristicCategorizer
import com.splitynab.ml.MlKitPromptCategorizer
import com.splitynab.ui.AppViewModel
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
