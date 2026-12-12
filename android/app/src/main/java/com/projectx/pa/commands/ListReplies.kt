package com.projectx.pa.commands

import com.projectx.pa.heard.HeardMessages
import com.projectx.pa.lists.ListItem
import com.projectx.pa.lists.matchingItems

// The phone's answers for lists and for messages read out. Short and calm, like the others (D-030).

private const val MAX_READ = 10

private fun quoted(items: List<String>): String = when (items.size) {
    1 -> items[0]
    2 -> "${items[0]} and ${items[1]}"
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

internal suspend fun listAdd(command: LocalCommand.ListAdd, phone: PhoneSide): LocalReply {
    val ids = phone.addListItems(command.list, command.items)
        ?: return LocalReply("That couldn’t be added. Each item can be 200 characters at most.")
    val what = quoted(command.items.take(ids.size))
    return LocalReply(
        "Added $what to your ${command.list} list.",
        undo = Undo(ItemKind.LIST_ITEM, ids.first(), ids.drop(1)),
    )
}

internal suspend fun listRead(list: String, phone: PhoneSide): LocalReply {
    val items = phone.listItems() ?: return LocalReply("Your lists couldn’t be read.")
    val open = items.filter { it.list == list && !it.done }
    if (open.isEmpty()) return LocalReply("Your $list list is empty.")
    val lines = open.take(MAX_READ).joinToString("\n") { "• ${it.text}" }
    val more = if (open.size > MAX_READ) "\nAnd ${open.size - MAX_READ} more on the Lists screen." else ""
    val count = if (open.size == 1) "1 thing" else "${open.size} things"
    return LocalReply("Your $list list has $count:\n$lines$more")
}

internal suspend fun listTick(command: LocalCommand.ListTick, phone: PhoneSide): LocalReply {
    val items = phone.listItems() ?: return LocalReply("Your lists couldn’t be read.")
    val found = matchingItems(items.filter { it.list == command.list }, command.item)
    return when {
        found.isEmpty() -> LocalReply("“${command.item}” isn’t on your ${command.list} list.")
        found.size > 1 -> LocalReply(
            "More than one item matches: " + quoted(found.map { it.text }) + ". Say the whole item.",
        )
        !phone.tickListItems(found.map(ListItem::id)) -> LocalReply("That couldn’t be ticked off. Try on the Lists screen.")
        else -> LocalReply(
            "Ticked ${found[0].text} off your ${command.list} list.",
            undo = Undo(ItemKind.LIST_ITEM, found[0].id, untick = true),
        )
    }
}

internal suspend fun listClear(list: String, phone: PhoneSide): LocalReply {
    val items = phone.listItems() ?: return LocalReply("Your lists couldn’t be read.")
    val found = items.filter { it.list == list }.map { FoundItem(ItemKind.LIST_ITEM, it.id, it.text) }
    if (found.isEmpty()) return LocalReply("Your $list list is already empty.")
    val shown = found.take(MAX_READ).joinToString("\n") { "• ${it.text}" }
    val more = if (found.size > MAX_READ) "\nAnd ${found.size - MAX_READ} more." else ""
    val question = if (found.size == 1) "Delete the 1 item on your $list list?" else "Delete all ${found.size} items on your $list list?"
    return LocalReply("$question It can’t be undone.\n$shown$more", toDelete = found)
}

internal fun heardText(heard: HeardMessages): LocalReply = when (heard) {
    HeardMessages.Off -> LocalReply(
        "Reading messages is off. Open Tools, then Messages, to switch it on and pick the apps. They stay on this phone.",
        open = LocalScreen.MESSAGES,
    )
    HeardMessages.NotInThisVersion -> LocalReply(
        "This version of Hayz can’t read your messages. Google blocks apps downloaded from a website from " +
            "seeing notifications, so reading messages aloud waits for the Play Store version.",
    )
    HeardMessages.Unreadable -> LocalReply("The messages couldn’t be read.")
    is HeardMessages.Found -> if (heard.messages.isEmpty()) {
        LocalReply("No new messages from the apps you picked.")
    } else {
        val lines = heard.messages.take(MAX_READ).joinToString("\n") { message ->
            val who = message.sender?.let { "$it on ${message.app}" } ?: message.app
            "• $who: ${message.text}"
        }
        val more = if (heard.messages.size > MAX_READ) "\nAnd ${heard.messages.size - MAX_READ} more." else ""
        val count = if (heard.messages.size == 1) "1 new message" else "${heard.messages.size} new messages"
        LocalReply("$count:\n$lines$more\nThey’re cleared from Hayz now. To answer, say “text” or “WhatsApp” and the name.")
    }
}
