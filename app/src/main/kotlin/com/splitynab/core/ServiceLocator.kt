package com.splitynab.core

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.splitynab.data.AppDatabase
import com.splitynab.data.SettingsStore
import com.splitynab.data.splitwise.SplitwiseApi
import com.splitynab.data.splitwise.SplitwiseRepository
import com.splitynab.data.ynab.YnabApi
import com.splitynab.data.ynab.YnabRepository
import com.splitynab.ml.CompositeCategorizer
import com.splitynab.ml.HeuristicCategorizer
import com.splitynab.ml.MlKitPromptCategorizer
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

    val ynabApi = ynabRetrofit.create(YnabApi::class.java)
    val splitwiseApi = splitwiseRetrofit.create(SplitwiseApi::class.java)

    ynabRepository = YnabRepository(ynabApi, settingsStore)
    splitwiseRepository = SplitwiseRepository(splitwiseApi, settingsStore)

    categorizer =
      CompositeCategorizer(
        primary = MlKitPromptCategorizer(context, db.trainingExampleDao()),
        fallback = HeuristicCategorizer(db.trainingExampleDao()),
      )

    initialized = true
  }
}

