package com.beautifuljsonsorter.di

import android.content.Context
import com.beautifuljsonsorter.core.security.SecretCipher
import com.beautifuljsonsorter.data.repository.DatasetRepository
import com.beautifuljsonsorter.data.repository.SettingsRepository
import com.beautifuljsonsorter.domain.json.JsonDatasetParser
import com.beautifuljsonsorter.network.PrivateImageNetworkClient

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val secretCipher = SecretCipher()
    val jsonDatasetParser = JsonDatasetParser()
    val privateImageNetworkClient = PrivateImageNetworkClient()
    val settingsRepository = SettingsRepository(appContext, secretCipher)
    val datasetRepository = DatasetRepository(appContext, jsonDatasetParser, privateImageNetworkClient)
}
