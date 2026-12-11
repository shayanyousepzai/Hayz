package com.projectx.pa.commands

import com.projectx.pa.lists.DEFAULT_LIST
import com.projectx.pa.lists.splitItems
import com.projectx.pa.lists.usableListName

// Lists, the morning brief, weather, a photo question and notifications as offline commands.
// English, like the other command words (D-015).

private val OPTIONS = setOf(RegexOption.IGNORE_CASE)
private fun re(pattern: String) = Regex(pattern, OPTIONS)

// A list's name: one to four words, for example "shopping" or "to do".
private fun name(n: Int) = """(?:(?<name$n>[\p{L}\p{N}'&-]+(?:\s+[\p{L}\p{N}'&-]+){0,3}?)\s+)?"""
private const val THE = """(?:the\s+|my\s+|our\s+)?"""

private val LIST_ADD = re("""^(?:add|put|write)\s+(?<items>.+?)\s+(?:to|on|onto|in|into)\s+$THE${name(1)}list$""")
private val LIST_READ = re(
    """^(?:what'?s|what is|whats|anything)\s+on\s+$THE${name(1)}list$|""" +
        """^(?:show|read|open|see|view|check|tell me)\s+(?:me\s+)?(?:out\s+)?$THE${name(2)}list$""",
)
private val SHOW_LISTS = re("""^(?:(?:show|open|see|view)\s+(?:me\s+)?(?:all\s+)?(?:my\s+)?lists|my lists|lists)$""")
private val LIST_TICK = re(
    """^(?:remove|delete|take|cross|tick|check|strike)(?:\s+off)?\s+(?<item>.+?)\s+(?:off\s+|from\s+|off of\s+|on\s+)$THE${name(1)}list$""",
)
private val LIST_CLEAR = re("""^(?:clear|empty|delete|wipe|erase)\s+$THE${name(1)}list$""")

private val BRIEF = re(
    """^(?:good morning|morning|gm|morning brief|my brief|brief me|daily brief|my day|""" +
        """what'?s (?:on )?my day(?: look like)?|what does my day look like|what'?s happening today|plan for today|""" +
        """what'?s (?:the )?plan (?:for )?today)$""",
)
private val WEATHER = re(
    """^(?:weather|the weather|weather today|today'?s weather|what'?s the weather(?: like)?(?: today)?|""" +
        """how'?s the weather(?: today)?|what is the weather(?: like)?(?: today)?|weather forecast|forecast|""" +
        """will it rain(?: today)?|is it going to rain(?: today)?)$""",
)
private val SET_CITY = re(
    """^(?:my (?:weather )?city is|set (?:my )?(?:weather )?city to|change (?:my )?(?:weather )?city to|""" +
        """(?:set )?(?:the )?weather city(?: is| to)?)\s+(?<city>[\p{L}][\p{L}\p{M}' .,-]{1,59})$""",
)
private val SET_CITY_USE = re("""^use\s+(?<city>.+?)\s+for (?:the )?weather$""")
private val PHOTO = re(
    """^(?:ask about (?:a |this |my )?(?:photo|picture|pic|image)|look at (?:this|a|my) (?:photo|picture|pic|image)|""" +
        """(?:take|send|attach|share) (?:a )?(?:photo|picture|pic)|what'?s in (?:this|my|a) (?:photo|picture|pic|image)|""" +
        """scan (?:this|a) (?:photo|picture|page|document)|read (?:this|a) (?:photo|picture|page|sign))$""",
)
private val NOTIFICATIONS = re(
    """^(?:(?:read|check|show)\s+(?:me\s+)?(?:my\s+)?(?:new\s+)?(?:notifications|messages|texts)(?:\s+(?:out|aloud))?|""" +
        """(?:any|do i have any)\s+(?:new\s+)?(?:notifications|messages|texts)|what did i miss|""" +
        """read (?:out )?my (?:new )?(?:notifications|messages)(?: aloud| out)?)$""",
)

// A name that this pattern doesn't have counts as not said.
private fun MatchResult.named(vararg names: String): String? = names.firstNotNullOfOrNull { name ->
    runCatching { groups[name] }.getOrNull()?.value?.trim()?.takeIf { it.isNotEmpty() }
}

/** The list a command names; "my list" means [DEFAULT_LIST]. Null for a name that can't be used. */
private fun listOf(match: MatchResult): String? = usableListName(match.named("name1", "name2") ?: DEFAULT_LIST)

/** The command in [core], or null. Checked before the older commands, so "remove milk from my list" is a list. */
fun moreCommand(core: String): LocalCommand? {
    controlIn(core)?.let { return LocalCommand.Control(it) }
    if (SHOW_LISTS.matches(core)) return LocalCommand.ShowLists
    LIST_ADD.matchEntire(core)?.let { match ->
        val list = listOf(match) ?: return null
        val items = splitItems(match.named("items").orEmpty())
        return if (items.isEmpty()) null else LocalCommand.ListAdd(list, items)
    }
    LIST_TICK.matchEntire(core)?.let { match ->
        val list = listOf(match) ?: return null
        return match.named("item")?.let { LocalCommand.ListTick(list, it) }
    }
    LIST_CLEAR.matchEntire(core)?.let { match -> return listOf(match)?.let { LocalCommand.ListClear(it) } }
    LIST_READ.matchEntire(core)?.let { match -> return listOf(match)?.let { LocalCommand.ListRead(it) } }
    if (BRIEF.matches(core)) return LocalCommand.Brief
    if (WEATHER.matches(core)) return LocalCommand.Weather
    (SET_CITY_USE.matchEntire(core) ?: SET_CITY.matchEntire(core))?.let { match ->
        return match.named("city")?.trim(' ', '.', ',')?.takeIf { it.isNotEmpty() }?.let { LocalCommand.SetCity(it) }
    }
    if (PHOTO.matches(core)) return LocalCommand.AskPhoto
    if (NOTIFICATIONS.matches(core)) return LocalCommand.ReadNotifications
    return null
}
