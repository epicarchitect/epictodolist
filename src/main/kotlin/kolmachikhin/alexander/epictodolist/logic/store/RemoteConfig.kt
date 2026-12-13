package kolmachikhin.alexander.epictodolist.logic.store

import androidx.annotation.Keep

@Keep
data class RemoteConfig(
    val ruStoreAppInfo: RuStoreAppInfo?,
)

@Keep
data class RuStoreAppInfo(
    val versionCode: Int?,
)
