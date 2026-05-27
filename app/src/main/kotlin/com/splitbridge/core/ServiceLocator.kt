package com.splitbridge.core

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.splitbridge.adapters.ml.CategorizerPortAdapter
import com.splitbridge.adapters.splitwise.SplitwisePortAdapter
import com.splitbridge.adapters.ynab.YnabPortAdapter
import com.splitbridge.BuildConfig
import com.splitbridge.auth.OAuthAppConfig
import com.splitbridge.auth.OAuthManager
import com.splitbridge.auth.OAuthProviderConfigResolver
import com.splitbridge.auth.OAuthTokenApi
import com.splitbridge.data.AppDatabase
import com.splitbridge.data.SettingsStore
import com.splitbridge.data.splitwise.SplitwiseApi
import com.splitbridge.data.splitwise.SplitwiseRepository
import com.splitbridge.data.ynab.YnabApi
import com.splitbridge.data.ynab.YnabRepository
import com.splitbridge.ml.CompositeCategorizer
import com.splitbridge.ml.HeuristicCategorizer
import com.splitbridge.ml.MlKitPromptCategorizer
import com.splitbridge.domain.model.SplitProposal
import com.splitbridge.domain.port.CategorizerPort
import com.splitbridge.domain.port.RuleStorePort
import com.splitbridge.domain.port.SplitwisePort
import com.splitbridge.domain.port.YnabPort
import com.splitbridge.domain.usecase.BuildReviewProposalUseCase
import com.splitbridge.domain.usecase.RunCoreDiagnosticsUseCase
import kotlinx.serialization.ExperimentalSerializationApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit

object ServiceLocator {
  private var initialized = false

  lateinit var settingsStore: SettingsStore
    private set
  lateinit var db: AppDatabase
    private set
  lateinit var ynabRepository: YnabRepository
    private set
  lateinit var splitwiseRepository: SplitwiseRepository
    private set
  lateinit var categorizer: CompositeCategorizer
    private set
  lateinit var ynabPort: YnabPort
    private set
  lateinit var splitwisePort: SplitwisePort
    private set
  lateinit var categorizerPort: CategorizerPort
    private set
  lateinit var ruleStorePort: RuleStorePort
    private set
  lateinit var buildReviewProposalUseCase: BuildReviewProposalUseCase
    private set
  lateinit var runCoreDiagnosticsUseCase: RunCoreDiagnosticsUseCase
    private set
  lateinit var oauthManager: OAuthManager
    private set

  @OptIn(ExperimentalSerializationApi::class)
  fun init(context: Context) {
    if (initialized) return

    settingsStore = SettingsStore(context)
    db = AppDatabase.create(context)

    val logging =
      HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC }

    val okHttp = OkHttpClient.Builder().addInterceptor(logging).build()

    val jsonConverter = AppJson.asConverterFactory("application/json".toMediaType())

    val ynabRetrofit =
      Retrofit.Builder()
        .baseUrl("https://api.ynab.com/v1/")
        .client(okHttp)
        .addConverterFactory(jsonConverter)
        .build()

    val splitwiseRetrofit =
      Retrofit.Builder()
        .baseUrl("https://secure.splitwise.com/api/v3.0/")
        .client(okHttp)
        .addConverterFactory(jsonConverter)
        .build()

    val oauthRetrofit =
      Retrofit.Builder()
        .baseUrl("https://api.ynab.com/")
        .client(okHttp)
        .addConverterFactory(jsonConverter)
        .build()

    val ynabApi = ynabRetrofit.create(YnabApi::class.java)
    val splitwiseApi = splitwiseRetrofit.create(SplitwiseApi::class.java)
    val oauthTokenApi = oauthRetrofit.create(OAuthTokenApi::class.java)

    oauthManager =
      OAuthManager(
        settingsStore = settingsStore,
        tokenApi = oauthTokenApi,
        configResolver =
          OAuthProviderConfigResolver(
            appConfig =
              OAuthAppConfig(
                ynabClientId = BuildConfig.YNAB_OAUTH_CLIENT_ID,
                ynabClientSecret = BuildConfig.YNAB_OAUTH_CLIENT_SECRET,
                splitwiseClientId = BuildConfig.SPLITWISE_OAUTH_CLIENT_ID,
                splitwiseClientSecret = BuildConfig.SPLITWISE_OAUTH_CLIENT_SECRET,
              )
          ),
      )

    ynabRepository = YnabRepository(ynabApi, settingsStore, oauthManager)
    splitwiseRepository = SplitwiseRepository(splitwiseApi, settingsStore, oauthManager)

    categorizer =
      CompositeCategorizer(
        primary =
          MlKitPromptCategorizer(
            trainingDao = db.trainingExampleDao(),
            merchantContextDao = db.merchantContextDao(),
            context = context,
          ),
        fallback = HeuristicCategorizer(db.trainingExampleDao()),
      )

    ynabPort = YnabPortAdapter(ynabRepository)
    splitwisePort = SplitwisePortAdapter(splitwiseRepository)
    categorizerPort = CategorizerPortAdapter(categorizer)
    ruleStorePort = NoopRuleStorePort()
    buildReviewProposalUseCase =
      BuildReviewProposalUseCase(
        ynabPort = ynabPort,
        categorizerPort = categorizerPort,
        ruleStorePort = ruleStorePort,
      )
    runCoreDiagnosticsUseCase =
      RunCoreDiagnosticsUseCase(
        ynabPort = ynabPort,
        splitwisePort = splitwisePort,
        categorizerPort = categorizerPort,
      )

    initialized = true
  }

  private class NoopRuleStorePort : RuleStorePort {
    override suspend fun upsertRule(ruleText: String) = Unit

    override suspend fun findPayeeRule(payee: String): SplitProposal? = null
  }
}
