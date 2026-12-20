package kolmachikhin.alexander.epictodolist.database.tasks.repeatable

import androidx.room.TypeConverter
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.time.DayOfWeek

class RecurrenceFrequencyConverter {

    @TypeConverter
    fun fromFrequency(value: RecurrenceFrequency?): String? = RecurrenceFrequencyCodec.encode(value)

    @TypeConverter
    fun toFrequency(value: String?): RecurrenceFrequency? = RecurrenceFrequencyCodec.decode(value)
}

object RecurrenceFrequencyCodec {

    fun encode(value: RecurrenceFrequency?): String? = value?.let { toJson(it).toString() }

    fun decode(value: String?): RecurrenceFrequency? {
        if (value.isNullOrBlank()) return null
        return fromJson(JsonParser.parseString(value).asJsonObject)
    }

    fun toJson(value: RecurrenceFrequency): JsonObject = JsonObject().apply {
        addProperty(
            "type",
            when (value) {
                is RecurrenceFrequency.Daily -> "daily"
                is RecurrenceFrequency.Weekly -> "weekly"
                is RecurrenceFrequency.Monthly -> "monthly"
                is RecurrenceFrequency.Yearly -> "yearly"
            },
        )
        addProperty("interval", value.interval)
        when (value) {
            is RecurrenceFrequency.Daily -> Unit

            is RecurrenceFrequency.Weekly -> add("dayOfWeekSet", daysToJson(value.dayOfWeekSet))

            is RecurrenceFrequency.Monthly -> {
                val config = value.config
                if (config == null) add("config", JsonNull.INSTANCE) else add("config", monthlyConfigToJson(config))
            }

            is RecurrenceFrequency.Yearly -> Unit
        }
    }

    private fun daysToJson(days: Set<DayOfWeek>): JsonArray = JsonArray().apply {
        days.sortedBy { it.value }.forEach { add(it.name) }
    }

    private fun monthlyConfigToJson(config: RecurrenceFrequency.Monthly.Config): JsonObject = JsonObject().apply {
        when (config) {
            is RecurrenceFrequency.Monthly.Config.OnDay -> {
                addProperty("type", "on_day")
                addProperty("dayOfMonth", config.dayOfMonth)
            }

            is RecurrenceFrequency.Monthly.Config.OnDayOfWeek -> {
                addProperty("type", "on_day_of_week")
                addProperty("weekIndex", config.weekIndex)
                addProperty("dayOfWeek", config.dayOfWeek.name)
            }
        }
    }

    fun fromJson(json: JsonObject): RecurrenceFrequency {
        val interval = json.get("interval").asInt
        return when (json.get("type").asString) {
            "daily" -> RecurrenceFrequency.Daily(interval)
            "weekly" -> RecurrenceFrequency.Weekly(interval, daysFromJson(json))
            "monthly" -> RecurrenceFrequency.Monthly(interval, monthlyConfigFromJson(json))
            "yearly" -> RecurrenceFrequency.Yearly(interval)
            else -> throw IllegalArgumentException("Unknown recurrence frequency")
        }
    }

    private fun daysFromJson(json: JsonObject): Set<DayOfWeek> {
        val days = HashSet<DayOfWeek>()
        val array = json.getAsJsonArray("dayOfWeekSet")
        if (array != null) {
            for (element in array) days.add(DayOfWeek.valueOf(element.asString))
        }
        return days
    }

    private fun monthlyConfigFromJson(json: JsonObject): RecurrenceFrequency.Monthly.Config? {
        val element = json.get("config")
        if (element == null || element.isJsonNull) return null
        val configJson = element.asJsonObject
        return when (configJson.get("type").asString) {
            "on_day" -> RecurrenceFrequency.Monthly.Config.OnDay(configJson.get("dayOfMonth").asInt)

            "on_day_of_week" -> RecurrenceFrequency.Monthly.Config.OnDayOfWeek(
                weekIndex = configJson.get("weekIndex").asInt,
                dayOfWeek = DayOfWeek.valueOf(configJson.get("dayOfWeek").asString),
            )

            else -> throw IllegalArgumentException("Unknown monthly recurrence config")
        }
    }
}
