package kolmachikhin.alexander.epictodolist.logic.store

data class RemoteConfig(
    val ruStoreAppInfo: RuStoreAppInfo?,
)

data class RuStoreAppInfo(
    val versionCode: Int?,
)
