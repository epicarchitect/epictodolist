package kolmachikhin.alexander.epictodolist.logic.appstate

import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kolmachikhin.alexander.epictodolist.BuildConfig
import kolmachikhin.alexander.epictodolist.R
import kolmachikhin.alexander.epictodolist.database.AppDatabase
import kolmachikhin.alexander.epictodolist.database.Model
import kolmachikhin.alexander.epictodolist.database.achievements.AchievementsRepository
import kolmachikhin.alexander.epictodolist.database.achievements.IncompleteAchievementModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeModel
import kolmachikhin.alexander.epictodolist.database.challenges.ChallengeTaskModel
import kolmachikhin.alexander.epictodolist.database.creator.CreatorModel
import kolmachikhin.alexander.epictodolist.database.creator.CreatorRepository
import kolmachikhin.alexander.epictodolist.database.hero.HeroModel
import kolmachikhin.alexander.epictodolist.database.hero.HeroRepository
import kolmachikhin.alexander.epictodolist.database.notifications.NotificationModel
import kolmachikhin.alexander.epictodolist.database.notifications.NotificationsRepository
import kolmachikhin.alexander.epictodolist.database.products.IncompleteProductModel
import kolmachikhin.alexander.epictodolist.database.products.ProductsRepository
import kolmachikhin.alexander.epictodolist.database.settings.SettingsModel
import kolmachikhin.alexander.epictodolist.database.settings.SettingsRepository
import kolmachikhin.alexander.epictodolist.database.skills.SkillModel
import kolmachikhin.alexander.epictodolist.database.skills.SkillsRepository
import kolmachikhin.alexander.epictodolist.database.status.StatusModel
import kolmachikhin.alexander.epictodolist.database.status.StatusRepository
import kolmachikhin.alexander.epictodolist.database.tasks.TaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.completed.CompletedTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.current.CurrentTaskModel
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequency
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RecurrenceFrequencyCodec
import kolmachikhin.alexander.epictodolist.database.tasks.repeatable.RepeatableTaskModel
import kolmachikhin.alexander.epictodolist.logic.Core
import kolmachikhin.alexander.epictodolist.logic.Logic
import kolmachikhin.alexander.epictodolist.ui.drag.ModelOrderManager
import kolmachikhin.alexander.epictodolist.util.json.JsonUtils

class AppStateLogic(core: Core) : Logic(core) {

    private val database by lazy { AppDatabase.getInstance(context) }

    private val achievementsRepository by lazy { AchievementsRepository.getInstance(context) }
    private val creatorRepository by lazy { CreatorRepository.getInstance(context) }
    private val heroRepository by lazy { HeroRepository.getInstance(context) }
    private val notificationsRepository by lazy { NotificationsRepository.getInstance(context) }
    private val productsRepository by lazy { ProductsRepository.getInstance(context) }
    private val settingsRepository by lazy { SettingsRepository.getInstance(context) }
    private val skillsRepository by lazy { SkillsRepository.getInstance(context) }
    private val statusRepository by lazy { StatusRepository.getInstance(context) }
    private val currentTasksOrderManager by lazy {
        ModelOrderManager<CurrentTaskModel>(
            context,
            "CurrentTasksFragment",
        )
    }
    private val repeatableTasksOrderManager by lazy {
        ModelOrderManager<RepeatableTaskModel>(
            context,
            "RepeatableTasksFragment",
        )
    }
    private val challengesOrderManager by lazy {
        ModelOrderManager<ChallengeModel>(
            context,
            "ChallengesFragment",
        )
    }
    private val skillsOrderManager by lazy {
        ModelOrderManager<SkillModel>(
            context,
            "SkillsFragment",
        )
    }

    override fun attachRef() {
        ready()
    }

    fun applyAppStateFromJson(json: JsonObject) {
        val state = try {
            AppStateImportNormalizer.normalize(
                appStateFromJson(json),
                legacy = readFormatVersion(json) < 2,
            )
        } catch (expected: IllegalArgumentException) {
            throw expected
        } catch (expected: Exception) {
            throw IllegalArgumentException(getString(R.string.import_error_invalid_file), expected)
        }
        database.runInTransaction {
            database.incompleteAchievementsDao().clear()
            database.challengesDao().clear()
            database.notificationsDao().clear()
            database.incompleteProductsDao().clear()
            database.skillsDao().clear()
            database.completedTasksDao().clear()
            database.currentTasksDao().clear()
            database.repeatableTasksDao().clear()
            database.heroDao().clear()
            database.creatorDao().clear()
            database.settingsDao().clear()
            database.statusDao().clear()
            database.incompleteAchievementsDao().saveList(state.achievements)
            database.challengesDao().insertList(state.challenges)
            database.creatorDao().save(state.creator)
            database.heroDao().save(state.hero)
            database.notificationsDao().saveList(state.notifications)
            database.incompleteProductsDao().saveList(state.products)
            database.settingsDao().save(state.settings)
            database.skillsDao().saveList(state.skills)
            database.statusDao().save(state.status)
            database.completedTasksDao().insertList(state.completedTasks)
            database.currentTasksDao().insertList(state.currentTasks)
            database.repeatableTasksDao().insertList(state.repeatableTasks)
        }
        currentTasksOrderManager.save(state.currentTasksOrder)
        repeatableTasksOrderManager.save(state.repeatableTasksOrder)
        challengesOrderManager.save(state.challengesOrder)
        skillsOrderManager.save(state.skillsOrder)
    }

    private val appState: AppState
        get() = AppState(
            BuildConfig.VERSION_CODE,
            achievementsRepository.incompleteLiveList.value!!,
            database.challengesDao().getList(),
            creatorRepository.creator,
            heroRepository.hero!!,
            notificationsRepository.liveList.value!!,
            productsRepository.incompleteLiveList.value!!,
            settingsRepository.settings,
            skillsRepository.liveList.value!!,
            statusRepository.status,
            database.completedTasksDao().getList(),
            database.currentTasksDao().getListIncludingDeleted(),
            database.repeatableTasksDao().getList(),
            currentTasksOrderManager.savedOrderIdList,
            repeatableTasksOrderManager.savedOrderIdList,
            challengesOrderManager.savedOrderIdList,
            skillsOrderManager.savedOrderIdList,
        )

    override fun postInit() {}

    fun clearOrder() {
        currentTasksOrderManager.clear()
        repeatableTasksOrderManager.clear()
        challengesOrderManager.clear()
        skillsOrderManager.clear()
    }

    fun appStateJson() = appStateToJson(appState)

    private fun appStateToJson(state: AppState) = JsonObject().apply {
        addProperty("formatVersion", FORMAT_VERSION)
        addProperty("epicVersion", state.epicVersion)
        add("achievements", achievementsToJson(state.achievements))
        add("challenges", challengesToJson(state.challenges))
        add("creator", creatorToJson(state.creator))
        add("hero", heroToJson(state.hero))
        add("notifications", notificationsToJsonArray(state.notifications))
        add("products", productsToJsonArray(state.products))
        add("settings", settingsToJson(state.settings))
        add("skills", skillsToJsonArray(state.skills))
        add("status", statusToJson(state.status))
        add("completedTasks", completedTasksToJsonArray(state.completedTasks))
        add("currentTasks", currentTasksToJsonArray(state.currentTasks))
        add("repeatableTasks", repeatableTasksToJsonArray(state.repeatableTasks))
        add("currentTasksOrder", JsonUtils.intListToJsonArray(state.currentTasksOrder))
        add("repeatableTasksOrder", JsonUtils.intListToJsonArray(state.repeatableTasksOrder))
        add("challengesOrder", JsonUtils.intListToJsonArray(state.challengesOrder))
        add("skillsOrder", JsonUtils.intListToJsonArray(state.skillsOrder))
    }

    private fun appStateFromJson(json: JsonObject): AppState {
        validateFormatVersion(json)
        for (key in REQUIRED_SINGLETON_KEYS) {
            val element = json.get(key)
            if (element == null || element.isJsonNull) {
                throw IllegalArgumentException(getString(R.string.import_error_invalid_file))
            }
        }
        return AppState(
            json.int("epicVersion"),
            achievementsFromJsonArray(json.array("achievements")),
            challengesFromJsonArray(json.array("challenges")),
            creatorFromJson(json.obj("creator")),
            heroFromJson(json.obj("hero")),
            notificationsFromJsonArray(json.array("notifications")),
            productsFromJsonArray(json.array("products")),
            settingsFromJson(json.obj("settings")),
            skillsFromJsonArray(json.array("skills")),
            statusFromJson(json.obj("status")),
            completedTasksFromJsonArray(json.array("completedTasks")),
            currentTasksFromJsonArray(json.array("currentTasks")),
            repeatableTasksFromJsonArray(json.array("repeatableTasks")),
            JsonUtils.intListFromJsonArray(json.array("currentTasksOrder")),
            JsonUtils.intListFromJsonArray(json.array("repeatableTasksOrder")),
            JsonUtils.intListFromJsonArray(json.array("challengesOrder")),
            JsonUtils.intListFromJsonArray(json.array("skillsOrder")),
        )
    }

    private fun validateFormatVersion(json: JsonObject) {
        val formatVersion = readFormatVersion(json)
        if (formatVersion > FORMAT_VERSION) {
            throw IllegalArgumentException(getString(R.string.import_error_unsupported_version))
        }
    }

    private fun readFormatVersion(json: JsonObject): Int = json.get("formatVersion")
        ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
        ?.asInt
        ?: 1

    private fun achievementsToJson(models: List<IncompleteAchievementModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(achievementToJson(m))
        return array
    }

    private fun achievementsFromJsonArray(array: JsonArray): ArrayList<IncompleteAchievementModel> {
        val list = ArrayList<IncompleteAchievementModel>()
        for (i in 0 until array.size()) list.add(achievementFromJson(array[i].asJsonObject))
        return list
    }

    private fun challengesToJson(models: List<ChallengeModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(challengeToJson(m))
        return array
    }

    private fun challengesFromJsonArray(array: JsonArray): ArrayList<ChallengeModel> {
        val list = ArrayList<ChallengeModel>()
        for (i in 0 until array.size()) list.add(challengeFromJson(array[i].asJsonObject))
        return list
    }

    private fun challengeTasksToJsonArray(models: List<ChallengeTaskModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(challengeTaskToJson(m))
        return array
    }

    private fun challengeTasksFromJsonArray(array: JsonArray): ArrayList<ChallengeTaskModel> {
        val list = ArrayList<ChallengeTaskModel>()
        for (i in 0 until array.size()) list.add(challengeTaskFromJson(array[i].asJsonObject))
        return list
    }

    private fun notificationsToJsonArray(models: List<NotificationModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(notificationToJson(m))
        return array
    }

    private fun notificationsFromJsonArray(array: JsonArray): ArrayList<NotificationModel> {
        val list = ArrayList<NotificationModel>()
        for (i in 0 until array.size()) list.add(notificationFromJson(array[i].asJsonObject))
        return list
    }

    private fun productsToJsonArray(models: List<IncompleteProductModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(productToJson(m))
        return array
    }

    private fun productsFromJsonArray(array: JsonArray): ArrayList<IncompleteProductModel> {
        val list = ArrayList<IncompleteProductModel>()
        for (i in 0 until array.size()) list.add(productFromJson(array[i].asJsonObject))
        return list
    }

    private fun skillsToJsonArray(models: List<SkillModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(skillToJson(m))
        return array
    }

    private fun skillsFromJsonArray(array: JsonArray): ArrayList<SkillModel> {
        val list = ArrayList<SkillModel>()
        for (i in 0 until array.size()) list.add(skillFromJson(array[i].asJsonObject))
        return list
    }

    private fun completedTasksToJsonArray(models: List<CompletedTaskModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(completedTaskToJson(m))
        return array
    }

    private fun completedTasksFromJsonArray(array: JsonArray): ArrayList<CompletedTaskModel> {
        val list = ArrayList<CompletedTaskModel>()
        for (i in 0 until array.size()) list.add(completedTaskFromJson(array[i].asJsonObject))
        return list
    }

    private fun currentTasksToJsonArray(models: List<CurrentTaskModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(currentTaskToJson(m))
        return array
    }

    private fun currentTasksFromJsonArray(array: JsonArray): ArrayList<CurrentTaskModel> {
        val list = ArrayList<CurrentTaskModel>()
        for (i in 0 until array.size()) list.add(currentTaskFromJson(array[i].asJsonObject))
        return list
    }

    private fun repeatableTasksToJsonArray(models: List<RepeatableTaskModel>?): JsonArray {
        val array = JsonArray()
        if (models == null) return array
        for (m in models) array.add(repeatableTaskToJson(m))
        return array
    }

    private fun repeatableTasksFromJsonArray(array: JsonArray): ArrayList<RepeatableTaskModel> {
        val list = ArrayList<RepeatableTaskModel>()
        for (i in 0 until array.size()) list.add(repeatableTaskFromJson(array[i].asJsonObject))
        return list
    }

    private fun statusToJson(model: StatusModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("idCounter", model.idCounter)
        json.addProperty("wastedCoins", model.wastedCoins)
        json.addProperty("earnedCoins", model.earnedCoins)
        json.addProperty("earnedCrystals", model.earnedCrystals)
        json.addProperty("wastedCrystals", model.wastedCrystals)
        json.addProperty("timeInApp", model.timeInApp)
        return json
    }

    private fun statusFromJson(json: JsonObject) = StatusModel(
        json.int("idCounter"),
        json.int("wastedCoins"),
        json.int("earnedCoins"),
        json.int("wastedCrystals"),
        json.int("earnedCrystals"),
        json.long("timeInApp"),
    )

    private fun skillToJson(model: SkillModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("title", model.title)
        json.addProperty("iconId", model.iconId)
        json.addProperty("attribute", model.attribute)
        json.addProperty("progress", model.progress)
        return json
    }

    private fun skillFromJson(json: JsonObject) = SkillModel(
        json.int("id"),
        json.string("title"),
        json.int("attribute"),
        json.int("iconId"),
        json.int("progress"),
    )

    private fun settingsToJson(model: SettingsModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("showTitleNav", model.showTitleNav)
        json.addProperty("showNewTaskNotification", model.showNewTaskNotification)
        json.addProperty("showHeaddress", model.showHeaddress)
        return json
    }

    private fun settingsFromJson(json: JsonObject) = SettingsModel(
        json.boolean("showTitleNav"),
        json.boolean("showNewTaskNotification"),
        "-1",
        json.boolean("showHeaddress"),
    )

    private fun productToJson(model: IncompleteProductModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("type", model.type)
        json.addProperty("countParts", model.countParts)
        return json
    }

    private fun productFromJson(json: JsonObject) = IncompleteProductModel(
        json.int("id"),
        json.int("type"),
        json.int("countParts"),
    )

    private fun notificationToJson(model: NotificationModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("title", model.title)
        json.addProperty("content", model.content)
        json.addProperty("time", model.time)
        return json
    }

    private fun notificationFromJson(json: JsonObject) = NotificationModel(
        json.int("id"),
        json.string("title"),
        json.string("content"),
        json.long("time"),
    )

    private fun heroToJson(model: HeroModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("name", model.name)
        json.addProperty("progress", model.progress)
        json.addProperty("gender", model.gender)
        json.addProperty("coins", model.coins)
        json.addProperty("crystals", model.crystals)
        json.addProperty("strength", model.strength)
        json.addProperty("intellect", model.intellect)
        json.addProperty("creation", model.creation)
        json.addProperty("health", model.health)
        json.addProperty("location", model.location)
        json.addProperty("backWeapon", model.backWeapon)
        json.addProperty("ears", model.ears)
        json.addProperty("body", model.body)
        json.addProperty("extras", model.extras)
        json.addProperty("beard", model.beard)
        json.addProperty("eyes", model.eyes)
        json.addProperty("brows", model.brows)
        json.addProperty("hair", model.hair)
        json.addProperty("colorBody", model.colorBody)
        json.addProperty("colorHair", model.colorHair)
        return json
    }

    private fun heroFromJson(json: JsonObject) = HeroModel(
        json.string("name"),
        json.int("progress"),
        json.int("gender"),
        json.int("coins"),
        json.int("crystals"),
        json.int("strength"),
        json.int("intellect"),
        json.int("creation"),
        json.int("health"),
        json.int("location"),
        json.int("backWeapon"),
        json.int("ears"),
        json.int("body"),
        json.int("extras"),
        json.int("beard"),
        json.int("eyes"),
        json.int("brows"),
        json.int("hair"),
        json.int("colorBody"),
        json.int("colorHair"),
    )

    private fun creatorToJson(model: CreatorModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.add("learnList", JsonUtils.boolListToJsonArray(model.learnList))
        return json
    }

    private fun creatorFromJson(json: JsonObject) = CreatorModel(
        JsonUtils.boolListFromJsonArray(json.array("learnList")),
    )

    private fun achievementToJson(model: IncompleteAchievementModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("isAchieved", model.isAchieved)
        return json
    }

    private fun achievementFromJson(json: JsonObject) = IncompleteAchievementModel(
        json.int("id"),
        json.boolean("isAchieved"),
    )

    private fun challengeToJson(model: ChallengeModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("title", model.title)
        json.addProperty("iconId", model.iconId)
        json.addProperty("isActive", model.isActive)
        json.addProperty("currentDay", model.currentDay)
        addNullableLong(json, "currentDayStartEpochDay", model.currentDayStartEpochDay)
        json.addProperty("needDays", model.needDays)
        json.addProperty("countFails", model.countFails)
        json.addProperty("countCompletes", model.countCompletes)
        json.add("tasks", challengeTasksToJsonArray(model.tasks))
        return json
    }

    private fun challengeFromJson(json: JsonObject) = ChallengeModel(
        json.int("id"),
        json.string("title"),
        challengeTasksFromJsonArray(json.array("tasks")),
        json.int("iconId"),
        json.boolean("isActive"),
        json.int("currentDay"),
        json.int("needDays"),
        json.int("countFails"),
        json.int("countCompletes"),
    ).apply {
        currentDayStartEpochDay = json.longOrNull("currentDayStartEpochDay")
    }

    private fun challengeTaskToJson(model: ChallengeTaskModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("isCompleted", model.isCompleted)
        json.add("currentTask", currentTaskToJson(model.currentTask))
        return json
    }

    private fun challengeTaskFromJson(json: JsonObject) = ChallengeTaskModel(
        json.int("id"),
        currentTaskFromJson(json.obj("currentTask")),
        json.boolean("isCompleted"),
    )

    private fun repeatableTaskToJson(model: RepeatableTaskModel?): JsonObject {
        val json = taskToJson(model)
        if (model == null) return json
        json.addProperty("copyTime", model.copyTime)
        json.addProperty("notCreateIfExists", model.notCreateIfExists)
        addNullableLong(json, "startEpochDay", model.startEpochDay)
        val frequency = RecurrenceFrequencyCodec.encode(model.frequency)
        if (frequency == null) json.add("frequency", JsonNull.INSTANCE) else json.addProperty("frequency", frequency)
        return json
    }

    private fun repeatableTaskFromJson(json: JsonObject): RepeatableTaskModel {
        val frequency = parseRepeatableFrequency(json)
        return RepeatableTaskModel(
            json.int("id"),
            json.string("content"),
            json.int("difficulty"),
            json.int("skillId"),
            frequency,
            json.long("copyTime"),
            json.boolean("notCreateIfExists"),
        ).apply {
            startEpochDay = json.longOrNull("startEpochDay") ?: json.longOrNull("nextOccurrenceEpochDay")
        }
    }

    private fun parseRepeatableFrequency(json: JsonObject): RecurrenceFrequency? {
        val element = json.get("frequency")
        return try {
            when {
                element == null -> RecurrenceFrequency.fromLegacyDays(
                    JsonUtils.boolListFromJsonArray(json.array("copyDays")),
                )

                element.isJsonNull -> null

                element.isJsonObject -> RecurrenceFrequencyCodec.fromJson(element.asJsonObject)

                else -> RecurrenceFrequencyCodec.decode(element.asString)
            }
        } catch (expected: IllegalArgumentException) {
            throw IllegalArgumentException(getString(R.string.import_error_invalid_file), expected)
        }
    }

    private fun completedTaskToJson(model: CompletedTaskModel?): JsonObject {
        val json = taskToJson(model)
        if (model == null) return json
        json.addProperty("completionDate", model.completionDate)
        json.addProperty("isDeleted", model.isDeleted)
        addOccurrenceJson(json, model)
        return json
    }

    private fun completedTaskFromJson(json: JsonObject) = CompletedTaskModel(
        json.int("id"),
        json.string("content"),
        json.int("difficulty"),
        json.int("skillId"),
        json.long("completionDate"),
        json.boolean("isDeleted"),
    ).apply {
        sourceType = json.intOrNull("sourceType")
        sourceId = json.intOrNull("sourceId")
        occurrenceEpochDay = json.longOrNull("occurrenceEpochDay")
    }

    private fun currentTaskToJson(model: CurrentTaskModel?): JsonObject {
        val json = taskToJson(model)
        if (model == null) return json
        json.add("notificationIds", JsonUtils.intListToJsonArray(model.notificationIds!!))
        json.addProperty("isDeleted", model.isDeleted)
        addOccurrenceJson(json, model)
        return json
    }

    private fun currentTaskFromJson(json: JsonObject) = CurrentTaskModel(
        json.int("id"),
        json.string("content"),
        json.int("difficulty"),
        json.int("skillId"),
        JsonUtils.intListFromJsonArray(json.array("notificationIds")),
    ).apply {
        isDeleted = json.boolean("isDeleted")
        sourceType = json.intOrNull("sourceType")
        sourceId = json.intOrNull("sourceId")
        occurrenceEpochDay = json.longOrNull("occurrenceEpochDay")
    }

    private fun taskToJson(model: TaskModel?): JsonObject {
        val json = modelToJson(model)
        if (model == null) return json
        json.addProperty("content", model.content)
        json.addProperty("difficulty", model.difficulty)
        json.addProperty("skillId", model.skillId)
        return json
    }

    private fun modelToJson(model: Model?): JsonObject {
        val json = JsonObject()
        if (model == null) return json
        json.addProperty("id", model.id)
        return json
    }

    private fun JsonObject.int(name: String): Int = get(name)?.takeIf { !it.isJsonNull }?.asInt ?: 0

    private fun JsonObject.long(name: String): Long = get(name)?.takeIf { !it.isJsonNull }?.asLong ?: 0L

    private fun JsonObject.string(name: String): String = get(name)?.takeIf { !it.isJsonNull }?.asString ?: ""

    private fun JsonObject.boolean(name: String): Boolean = get(name)?.takeIf { !it.isJsonNull }?.asBoolean ?: false

    private fun JsonObject.intOrNull(name: String): Int? = get(name)?.takeIf { !it.isJsonNull }?.asInt

    private fun JsonObject.longOrNull(name: String): Long? = get(name)?.takeIf { !it.isJsonNull }?.asLong

    private fun addNullableInt(
        json: JsonObject,
        name: String,
        value: Int?,
    ) {
        if (value == null) json.add(name, JsonNull.INSTANCE) else json.addProperty(name, value)
    }

    private fun addNullableLong(
        json: JsonObject,
        name: String,
        value: Long?,
    ) {
        if (value == null) json.add(name, JsonNull.INSTANCE) else json.addProperty(name, value)
    }

    private fun addOccurrenceJson(
        json: JsonObject,
        task: TaskModel,
    ) {
        val current = task as? CurrentTaskModel
        val completed = task as? CompletedTaskModel
        val sourceType = current?.sourceType ?: completed?.sourceType
        val sourceId = current?.sourceId ?: completed?.sourceId
        val occurrence = current?.occurrenceEpochDay ?: completed?.occurrenceEpochDay
        addNullableInt(json, "sourceType", sourceType)
        addNullableInt(json, "sourceId", sourceId)
        addNullableLong(json, "occurrenceEpochDay", occurrence)
    }

    private fun JsonObject.array(name: String): JsonArray = when {
        !has(name) || get(name).isJsonNull -> JsonArray()
        else -> get(name).asJsonArray
    }

    private fun JsonObject.obj(name: String): JsonObject = when {
        !has(name) || get(name).isJsonNull -> JsonObject()
        else -> get(name).asJsonObject
    }

    companion object {
        private const val FORMAT_VERSION = 4

        private val REQUIRED_SINGLETON_KEYS = listOf(
            "creator",
            "hero",
            "settings",
            "status",
        )
    }
}
