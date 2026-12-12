// Tests for what the iPhone does on its own: commands, times, repeats, reminders, memories, lists,
// the morning brief, "Hey Z" and sign-in. The cases are copied from the Android tests
// (OfflineRouterTest, TimeWordsTest, RepeatWordsTest, MoreCommandsTest, RemindersTest,
// MemoriesTest, ListsTest, BriefTest, WakePhraseTest), so both apps follow the same rules.

import Foundation

private let india = TimeZone(identifier: "Asia/Kolkata")!

private func on(_ day: Int, _ hour: Int, _ minute: Int = 0) -> Date {
    var parts = DateComponents()
    parts.year = 2026; parts.month = 12; parts.day = day; parts.hour = hour; parts.minute = minute
    return calendar(india).date(from: parts)!
}

// MARK: - Pretend parts

final class PretendAlarms: ReminderAlarms {
    var scheduled: [Int: Int64] = [:]
    func schedule(_ reminder: Reminder) { scheduled[reminder.id] = reminder.at }
    func cancel(_ id: Int) { scheduled[id] = nil }
}

/// A phone whose lists are real (kept in a temporary folder) and whose controls always work.
@MainActor
final class PretendPhone: PhoneSide {
    let lists: Lists
    var notes: [String] = []
    var reminders: [(String, Int64, Repeat)] = []
    var memories: [String] = []
    var lastControl: PhoneControl?

    init(clock: @escaping () -> Int64) {
        lists = Lists(store: FileListStore(folder: temporaryFolder()), clock: clock)
    }

    func run(_ action: PhoneAction) async -> ActionStatus { .done }
    func addNote(_ text: String) -> Int? { notes.append(text); return notes.count }
    func addReminder(_ text: String, at: Int64, repeatKind: Repeat) -> Int? {
        reminders.append((text, at, repeatKind)); return reminders.count
    }
    func addMemory(_ text: String) -> Int? { memories.append(text); return memories.count }
    func memoriesAbout(_ topic: String) -> [Memory]? { [] }
    func find(_ words: String, kind: ItemKind?, all: Bool) -> [FoundItem]? { [] }
    func notificationsAllowed() async -> Bool { true }
    func control(_ control: PhoneControl) async -> ControlResult {
        lastControl = control
        switch control {
        case .battery: return .batteryLevel(percent: 72, charging: true)
        case .volume, .ringer, .wifi, .bluetooth: return .notAllowed
        default: return .done
        }
    }
    func addListItems(_ list: String, _ items: [String]) -> [Int]? { lists.add(list, items) }
    func listItems() -> [ListItem]? { lists.state.items }
    func tickListItems(_ ids: [Int]) -> Bool { ids.allSatisfy { lists.setDone($0, true) } }
    func briefFacts(_ now: Date, zone: TimeZone) -> BriefFacts? { BriefFacts(reminders: [], openItems: [], newestNote: nil) }
    func weather() async -> WeatherAnswer { .noCity }
    func setCity(_ city: String) async -> CityAnswer { .saved("\(city), India") }
}

// MARK: - Commands

@MainActor
func offlineCommands() {
    // Friday 4 December 2026, 14:00 in India.
    let now = on(4, 14)
    func r(_ text: String, _ pending: Pending? = nil) -> LocalCommand? { route(text, now: now, zone: india, pending: pending) }
    func remind(_ text: String, _ at: Date, tomorrow: Bool = false, _ said: RepeatSaid? = nil) -> LocalCommand {
        .remind(text: text, moment: Moment(at: at, tomorrow: tomorrow), repeatSaid: said)
    }

    equal(r("what time is it"), .tellTime, "time")
    equal(r("Hey Hayz, what's the time?"), .tellTime, "time with a greeting")
    equal(r("what's the date"), .tellDate, "date")
    equal(r("open YouTube"), .openApp("YouTube"), "open app")
    equal(r("please launch the Spotify app"), .openApp("Spotify"), "launch app")
    equal(r("open my notes"), .showNotes, "notes screen")
    equal(r("open reminders"), .showReminders, "reminders screen")
    equal(r("open memory"), .showMemories, "memory screen")

    equal(r("set an alarm for 6:30 am"), .alarm(hour: 6, minute: 30), "alarm")
    equal(r("alarm at 18:00"), .alarm(hour: 18, minute: 0), "24-hour alarm")
    equal(r("wake me up at 7 in the morning"), .alarm(hour: 7, minute: 0), "wake me")
    equal(r("set an alarm for 6"), .ask(.alarmAmPm(hour: 6, minute: 0)), "am or pm asked")
    equal(r("set an alarm"), .ask(.alarmTime), "alarm time asked")
    equal(r("pm", .alarmAmPm(hour: 6, minute: 0)), .alarm(hour: 18, minute: 0), "pm answer")
    equal(r("in the morning", .alarmAmPm(hour: 6, minute: 0)), .alarm(hour: 6, minute: 0), "morning answer")
    equal(r("7:15 am", .alarmTime), .alarm(hour: 7, minute: 15), "time answer")

    equal(r("set a timer for 10 minutes"), .timer(seconds: 600), "timer")
    equal(r("timer 1 hour 30 minutes"), .timer(seconds: 5_400), "long timer")
    equal(r("start a 5 minute timer"), .timer(seconds: 300), "5 minute timer")
    equal(r("set a timer"), .ask(.timerLength), "length asked")
    equal(r("90 seconds", .timerLength), .timer(seconds: 90), "length answer")
    check(r("set a timer for 2 days") == nil, "too long a timer")

    equal(r("note buy milk"), .note("buy milk"), "note")
    equal(r("take a note: Ali's flight lands at 9"), .note("Ali's flight lands at 9"), "take a note")
    equal(r("make a note that the gate code changed"), .note("the gate code changed"), "make a note")
    equal(r("take a note"), .ask(.noteText), "note text asked")
    equal(r("call the bank", .noteText), .note("call the bank"), "note answer")

    equal(r("remind me to call mum at 6 pm"), remind("call mum", on(4, 18)), "reminder")
    equal(r("remind me to take 2 pills at 9am tomorrow"), remind("take 2 pills", on(5, 9), tomorrow: true), "tomorrow")
    equal(r("remind me to check the oven in 10 minutes"), remind("check the oven", on(4, 14, 10)), "in 10 minutes")
    equal(r("remind me tomorrow at 6pm to call mum"), remind("call mum", on(5, 18), tomorrow: true), "time first")
    equal(r("remind me in an hour to stretch"), remind("stretch", on(4, 15)), "in an hour")
    equal(r("remind me to water the plants at 9 am"), remind("water the plants", on(5, 9), tomorrow: true), "past is tomorrow")
    equal(r("remind me to call mum"), .ask(.reminderTime(text: "call mum", day: .any, repeatSaid: nil)), "time asked")
    equal(r("at 6 pm", .reminderTime(text: "call mum", day: .any, repeatSaid: nil)), remind("call mum", on(4, 18)), "time answer")
    equal(r("6pm", .reminderTime(text: "call mum", day: .tomorrow, repeatSaid: nil)),
          remind("call mum", on(5, 18), tomorrow: true), "day kept")
    let ampm = Pending.reminderAmPm(text: "call mum", hour: 6, minute: 0, day: .any, repeatSaid: nil)
    equal(r("remind me to call mum at 6"), .ask(ampm), "am or pm for a reminder")
    equal(r("pm", ampm), remind("call mum", on(4, 18)), "pm reminder")
    equal(r("am", ampm), remind("call mum", on(5, 6), tomorrow: true), "am reminder")
    equal(r("never mind", .timerLength), .neverMind, "never mind")
    equal(r("what time is it", .reminderTime(text: "call mum", day: .any, repeatSaid: nil)), .tellTime, "something else")
    check(r("tell me a joke", .alarmTime) == nil, "chat instead of an answer")
    equal(r("show my reminders"), .showReminders, "show reminders")

    equal(r("remember that I parked on level 3"), .remember("I parked on level 3"), "remember")
    equal(r("Please remember: the wifi box is in the hall."), .remember("the wifi box is in the hall"), "remember politely")
    equal(r("my car is on level 3, remember this"), .remember("my car is on level 3"), "remember after")
    equal(r("don't forget Ali's birthday is 3 May"), .remember("Ali's birthday is 3 May"), "don't forget")
    equal(r("remember"), .ask(.memoryText), "memory asked")
    equal(r("yaad rakhna ki meri car level 3 pe hai"), .remember("meri car level 3 pe hai"), "Hinglish")
    equal(r("मेरी कार लेवल 3 पर है, याद रखना"), .remember("मेरी कार लेवल 3 पर है"), "Hindi")
    equal(r("what do you remember"), .showMemories, "show memories")
    equal(r("what do you remember about parking?"), .recall("parking"), "recall")

    equal(r("delete the note about milk"), .delete(words: "milk", kind: .note, all: false), "delete note")
    equal(r("cancel my reminder to call mum"), .delete(words: "call mum", kind: .reminder, all: false), "cancel reminder")
    equal(r("forget parking"), .delete(words: "parking", kind: .memory, all: false), "forget")
    equal(r("delete all notes"), .delete(words: "", kind: .note, all: true), "delete all notes")
    equal(r("delete everything"), .deleteEverything, "everything is not done by command")
    check(r("cancel my subscription") == nil, "cancel something else")
    equal(r("help"), .help, "help")

    equal(r("call Ali Khan"), .call("Ali Khan"), "call")
    equal(r("text Ali saying I'm running late"), .text(name: "Ali", body: "I'm running late"), "text")
    equal(r("whatsapp Sara that see you at 5"), .whatsApp(name: "Sara", body: "see you at 5"), "WhatsApp")
    for chat in ["text Ali I'm late", "call me later", "set an alarm for in 10 minutes", "remind me", "tell me a joke",
                 "what's the capital of France?", "write me a poem about notes", "the alarming rise of prices", ""] {
        check(r(chat) == nil, "goes to the AI: \(chat)")
    }

    // Phone controls, music, lists and the brief.
    equal(r("turn on the torch"), .control(.torch(on: true)), "torch on")
    equal(r("hey hayz, flashlight off please"), .control(.torch(on: false)), "torch off")
    equal(r("volume up"), .control(.volume(.up)), "volume")
    equal(r("put my phone on silent"), .control(.ringer(.silent)), "silent")
    equal(r("how much battery do I have left?"), .control(.battery), "battery")
    equal(r("turn on wifi"), .control(.wifi), "wifi")
    equal(r("play music"), .control(.media(.play)), "play")
    equal(r("skip this track"), .control(.media(.next)), "next")
    check(r("play despacito") == nil && r("stop") == nil, "not music commands")
    equal(r("add milk, eggs and bread to my shopping list"), .listAdd(list: "shopping", items: ["milk", "eggs", "bread"]), "add")
    equal(r("add call the bank to my to do list"), .listAdd(list: "to-do", items: ["call the bank"]), "to-do")
    equal(r("what's on my shopping list?"), .listRead("shopping"), "read list")
    equal(r("remove milk from my shopping list"), .listTick(list: "shopping", item: "milk"), "tick")
    equal(r("clear my shopping list"), .listClear("shopping"), "clear")
    equal(r("show my lists"), .showLists, "lists screen")
    equal(r("Good morning!"), .brief, "brief")
    equal(r("what's the weather like today"), .weather, "weather")
    equal(r("my weather city is New Delhi"), .setCity("New Delhi"), "city")
    check(r("use whatsapp") == nil, "not a city")
    equal(r("ask about a photo"), .askPhoto, "photo")
    equal(r("read my messages"), .readNotifications, "notifications")
}

@MainActor
func timeWords() {
    equal(timeIn("at 6:30 pm"), .exact(hour: 18, minute: 30, day: .any), "6:30 pm")
    equal(timeIn("6.30pm"), .exact(hour: 18, minute: 30, day: .any), "6.30pm")
    equal(timeIn("6 a.m."), .exact(hour: 6, minute: 0, day: .any), "a.m.")
    equal(timeIn("at 12:15 am"), .exact(hour: 0, minute: 15, day: .any), "12:15 am")
    equal(timeIn("12 pm"), .exact(hour: 12, minute: 0, day: .any), "12 pm")
    check(timeIn("13 pm") == nil, "13 pm")
    equal(timeIn("18:30"), .exact(hour: 18, minute: 30, day: .any), "18:30")
    check(timeIn("24:00") == nil && timeIn("at 7:75") == nil, "bad 24-hour times")
    equal(timeIn("at 6"), .ambiguous(hour: 6, minute: 0, day: .any), "at 6")
    equal(timeIn("tomorrow at 6:30"), .ambiguous(hour: 6, minute: 30, day: .tomorrow), "tomorrow at 6:30")
    equal(timeIn("at 7 in the evening"), .exact(hour: 19, minute: 0, day: .any), "evening")
    equal(timeIn("tonight at 9"), .exact(hour: 21, minute: 0, day: .today), "tonight")
    equal(timeIn("at 2 at night"), .exact(hour: 2, minute: 0, day: .any), "2 at night")
    equal(timeIn("tomorrow at noon"), .exact(hour: 12, minute: 0, day: .tomorrow), "noon")
    equal(timeIn("tomorrow"), .noTime(day: .tomorrow), "day only")
    for bad in ["2", "buy 2", "", "tomorrow at 6 pm today", "in a while"] { check(timeIn(bad) == nil, "not a time: \(bad)") }
    equal(timeIn("in 1 hour and 30 minutes"), .after(seconds: 5_400), "in 1 hour 30")
    equal(timeIn("in half an hour"), .after(seconds: 1_800), "half an hour")
    equal(timeIn("in an hour and a half"), .after(seconds: 5_400), "an hour and a half")
    equal(secondsIn("1 hr 5 min"), 3_900, "1 hr 5 min")
    check(secondsIn("ten minutes of fun") == nil && secondsIn("0 seconds") == nil, "not lengths")

    let now = on(4, 14)
    let morning = nextMoment(hour: 9, minute: 0, day: .any, now: now, zone: india)
    check(morning.tomorrow && morning.at == on(5, 9), "a past time is tomorrow")
    let evening = nextMoment(hour: 18, minute: 0, day: .any, now: now, zone: india)
    check(!evening.tomorrow && evening.at == on(4, 18), "a later time is today")
    check(nextMoment(hour: 18, minute: 0, day: .tomorrow, now: now, zone: india).at == on(5, 18), "tomorrow")
    check(momentAfter(seconds: 12 * 3600, now: now, zone: india).tomorrow, "12 hours on is tomorrow")
    equal(choose(hour: 6, minute: 30, day: .any, pm: true), .exact(hour: 18, minute: 30, day: .any), "pm chosen")
    equal(choose(hour: 12, minute: 0, day: .any, pm: false), .exact(hour: 0, minute: 0, day: .any), "12 am is midnight")
}

@MainActor
func repeatWords() {
    // Friday 11 December 2026, 4 pm in India.
    let now = on(11, 16)
    func r(_ text: String, _ pending: Pending? = nil) -> LocalCommand? { route(text, now: now, zone: india, pending: pending) }
    func remind(_ text: String, _ at: Date, _ tomorrow: Bool, _ said: RepeatSaid?) -> LocalCommand {
        .remind(text: text, moment: Moment(at: at, tomorrow: tomorrow), repeatSaid: said)
    }
    let daily = RepeatSaid(repeatKind: .daily)
    equal(r("remind me to take vitamins every day at 8 am"), remind("take vitamins", on(12, 8), true, daily), "every day")
    equal(r("remind me every day to stretch at 6 pm"), remind("stretch", on(11, 18), false, daily), "every day first")
    equal(r("remind me daily at 5 pm to drink water"), remind("drink water", on(11, 17), false, daily), "daily")
    equal(r("remind me every morning at 8 to check email"),
          remind("check email", on(12, 8), true, RepeatSaid(repeatKind: .daily, pm: false)), "every morning")
    equal(r("remind me to go to the gym every weekday at 7 am"),
          remind("go to the gym", on(14, 7), true, RepeatSaid(repeatKind: .weekdays)), "weekdays skip the weekend")
    equal(r("remind me every monday at 9 pm to put the bins out"),
          remind("put the bins out", on(14, 21), true, RepeatSaid(repeatKind: .weekly, weekday: 2)), "every monday")
    equal(r("remind me to call grandma on sundays at 11 am"),
          remind("call grandma", on(13, 11), true, RepeatSaid(repeatKind: .weekly, weekday: 1)), "on sundays")
    let asked = Pending.reminderTime(text: "water the plants", day: .any, repeatSaid: daily)
    equal(r("remind me to water the plants every day"), .ask(asked), "repeat kept for the time")
    equal(r("7 pm", asked), remind("water the plants", on(11, 19), false, daily), "answer keeps the repeat")
    equal(r("remind me to check the daily report at 5 pm"), remind("check the daily report", on(11, 17), false, nil),
          "a word in the middle is not a repeat")
    check(repeatIn("call mum at 6 pm") == nil, "no repeat words")

    // The next time a repeating reminder rings.
    equal(nextRepeat(on(11, 8), .daily, now: on(11, 16), zone: india), on(12, 8), "daily moves on a day")
    equal(nextRepeat(on(11, 8), .weekdays, now: on(11, 16), zone: india), on(14, 8), "weekdays skip to Monday")
    equal(nextRepeat(on(11, 8), .weekly, now: on(11, 16), zone: india), on(18, 8), "weekly moves on a week")
    check(nextRepeat(on(11, 8), .none, now: on(11, 16), zone: india) == nil, "once never repeats")
    equal(Repeat.of(9), .none, "unknown repeat is once")
}

@MainActor
func remindersMemoriesLists() {
    var now = millisOf(on(11, 16))
    let alarms = PretendAlarms()
    let reminders = Reminders(store: FileReminderStore(folder: temporaryFolder()), alarms: alarms, clock: { now },
                              zone: { india })
    check(reminders.add("call mum", at: now - 1) == nil, "past time refused")
    check(reminders.add("   ", at: now + 60_000) == nil, "empty refused")
    check(reminders.add(String(repeating: "a", count: maxReminderChars + 1), at: now + 60_000) == nil, "long refused")
    let once = reminders.add("call mum", at: millisOf(on(11, 18)))
    let daily = reminders.add("vitamins", at: millisOf(on(12, 8)), repeatKind: .daily)
    check(once != nil && daily != nil, "saved")
    equal(alarms.scheduled.count, 2, "both scheduled")
    equal(reminders.state.upcoming.count, 2, "both upcoming")

    now = millisOf(on(12, 9))
    let missed = reminders.restore()
    equal(missed.count, 2, "both missed while closed")
    equal(alarms.scheduled[daily!], millisOf(on(13, 8)), "the daily one moves on")
    equal(reminders.state.upcoming.map(\.text), ["vitamins"], "the one-off is past")
    equal(reminders.state.past.map(\.text), ["call mum"], "and listed as past")
    check(reminders.delete(daily!) && alarms.scheduled[daily!] == nil, "cancelled")

    let reopened = Reminders(store: FileReminderStore(folder: temporaryFolder()), alarms: NoAlarms(), clock: { now })
    reopened.refresh()
    equal(reopened.state.upcoming.count, 0, "a new folder starts empty")

    // Memories
    let memories = Memories(store: FileMemoryStore(folder: temporaryFolder()), clock: { now })
    check(memories.add("  ") == nil, "empty memory refused")
    let parked = memories.add("I parked on level 3")
    _ = memories.add("Ali's birthday is 3 May")
    check(parked != nil, "memory saved")
    equal(memories.about("parked")?.map(\.text) ?? [], ["I parked on level 3"], "matched by a word")
    equal(memories.about("birthday")?.map(\.text) ?? [], ["Ali's birthday is 3 May"], "matched by another word")
    check(memories.edit(parked!, "I parked on level 4"), "edited")
    check(looksSecret("my card is 4242 4242 4242 4242"), "card number spotted")
    check(looksSecret("the password is hunter2"), "password spotted")
    check(!looksSecret("Ali's birthday is 3 May"), "a date is not a secret")
    check(memories.deleteAll() && memories.state.memories?.isEmpty == true, "all memories deleted")

    // Lists
    let lists = Lists(store: FileListStore(folder: temporaryFolder()), clock: { now })
    let ids = lists.add("shopping", ["milk", "eggs"]) ?? []
    equal(ids.count, 2, "two items")
    check(lists.add("shopping", [String(repeating: "a", count: maxListItemChars + 1)]) == nil, "long item refused")
    check(lists.setDone(ids[0], true), "ticked")
    equal(lists.state.names, ["shopping"], "one list")
    check(lists.clearDone("shopping"), "ticked cleared")
    equal(lists.state.itemsOf("shopping").map(\.text), ["eggs"], "eggs left")
    equal(splitItems("milk, eggs and bread"), ["milk", "eggs", "bread"], "split")
    equal(usableListName("To Do"), "to-do", "to-do name")
}

@MainActor
func localReplies() async {
    let now = on(11, 16)
    let phone = PretendPhone(clock: { millisOf(now) })
    func h(_ text: String) async -> LocalReply {
        guard let command = route(text, now: now, zone: india) else { return LocalReply(text: "(to the AI)") }
        return await handle(command, now: now, zone: india, phone: phone)
    }
    equal(await h("torch on").text, "Torch on.", "torch")
    equal(await h("battery level").text, "The battery is at 72%, and charging.", "battery")
    check(await h("silent mode").text.hasPrefix("An iPhone doesn’t let apps switch silent mode"), "silent is not allowed")
    check(await h("volume up").text.hasPrefix("An iPhone doesn’t let apps change the volume"), "volume is not allowed")
    equal(await h("pause").text, "Asked the Music app to pause.", "music")
    let added = await h("add milk and eggs to my shopping list")
    equal(added.text, "Added milk and eggs to your shopping list.", "added")
    equal(added.undo?.ids.count, 2, "both can be undone")
    equal(await h("what's on my shopping list").text, "Your shopping list has 2 things:\n• milk\n• eggs", "read")
    let ticked = await h("tick off milk on the shopping list")
    equal(ticked.text, "Ticked milk off your shopping list.", "ticked")
    check(ticked.undo?.untick == true, "undo puts it back")
    equal(await h("remove bread from my shopping list").text, "“bread” isn’t on your shopping list.", "not on the list")
    equal(await h("what's on my list").text, "Your to-do list is empty.", "empty list")
    let clear = await h("clear my shopping list")
    check(clear.text.hasPrefix("Delete all 2 items on your shopping list?") && clear.toDelete.count == 2, "clear asks first")
    check(await h("my weather city is New Delhi").text.hasPrefix("Weather city set to New Delhi, India."), "city")
    equal(await h("take a photo").open, .photo, "photo screen")
    check(await h("read my messages").text.contains("iPhone"), "notifications explained")
    let reminder = await h("remind me to call mum every day at 6 pm")
    check(reminder.undo?.kind == .reminder && phone.reminders.last?.2 == .daily, "repeating reminder saved")
    let note = await h("note buy milk")
    check(note.undo?.kind == .note && phone.notes == ["buy milk"], "note saved")
    check(await h("tell me a joke").text == "(to the AI)", "chat goes to the AI")

    // The morning brief.
    let facts = BriefFacts(reminders: [TodayReminder(text: "call mum", at: millisOf(on(11, 18)))],
                           openItems: [(list: "shopping", count: 2), (list: "to-do", count: 0)], newestNote: "buy milk\nand eggs")
    let brief = briefText(on(11, 8), zone: india, facts: facts, weather: .noCity)
    check(brief.hasPrefix("Good morning! It’s Friday, 11 December."), "brief opens with the day")
    check(brief.contains("1 reminder today:\n• 6:00 PM, call mum"), "today's reminder")
    check(brief.contains("On your lists: 2 on shopping.") && !brief.contains("to-do"), "only lists with something on")
    check(brief.contains("Newest note: buy milk") && !brief.contains("and eggs"), "first line of the newest note")
    check(briefText(on(11, 8), zone: india, facts: nil, weather: .offline).contains("couldn’t be read"), "unreadable facts")
    equal(skyWords(61), "rainy", "sky")
    let forecast = Data(#"{"current":{"temperature_2m":24.4,"weather_code":2},"daily":{"temperature_2m_min":[18.2],"temperature_2m_max":[29.7],"precipitation_probability_max":[10]}}"#.utf8)
    equal(reportFrom(forecast, place: "Delhi"),
          .report(place: "Delhi", now: 24, low: 18, high: 30, rainChance: 10, sky: "partly cloudy"), "forecast read")
    check(placeSearchURL("New Delhi")?.absoluteString.contains("New%20Delhi") == true, "city in the address")
}

@MainActor
func wakeAndSignIn() {
    for heard in ["hey z", "Hey Zee, what's the time", "ok hey zed", "hey, z!", "hay z"] {
        check(heardWakePhrase(heard), "wakes on: \(heard)")
    }
    for heard in ["hey zara", "they zoomed", "hazy", "hey", "z"] { check(!heardWakePhrase(heard), "stays asleep: \(heard)") }
    check(isNewWake(now: 10_000, last: nil) && !isNewWake(now: 11_000, last: 10_000) && isNewWake(now: 13_000, last: 10_000),
          "one wake per phrase")
    check(shouldSpot(handsFreeOn: true, micAllowed: true, inView: true, hayzUsingMic: false), "spots when on")
    check(!shouldSpot(handsFreeOn: true, micAllowed: true, inView: false, hayzUsingMic: false), "never in the background")
    check(!shouldSpot(handsFreeOn: true, micAllowed: true, inView: true, hayzUsingMic: true), "not while Hayz listens")

    check(looksLikeEmail("ali@example.com") && !looksLikeEmail("ali@") && !looksLikeEmail("ali example.com"), "emails")
    let plist: [String: Any] = ["API_KEY": "key", "PROJECT_ID": "hayz-fbe13", "BUNDLE_ID": "com.projectx.pa.ios",
                                "CLIENT_ID": "123-abc.apps.googleusercontent.com",
                                "REVERSED_CLIENT_ID": "com.googleusercontent.apps.123-abc"]
    let config = FirebaseConfig(plist)
    check(config?.hasGoogle == true, "Google sign-in available with a client")
    equal(config?.googleRedirect, "com.googleusercontent.apps.123-abc:/oauth2redirect", "redirect")
    check(FirebaseConfig(["PROJECT_ID": "x"]) == nil, "no key, no sign-in")
    let url = config.flatMap { googleSignInURL($0, verifier: "v", state: "s") }?.absoluteString ?? ""
    check(url.hasPrefix("https://accounts.google.com/") && url.contains("code_challenge_method=S256") && url.contains("state=s"),
          "Google address")
    equal(googleAnswer(URL(string: "com.googleusercontent.apps.123-abc:/oauth2redirect?state=s&code=abc")!, state: "s"),
          .code("abc"), "code taken")
    equal(googleAnswer(URL(string: "com.googleusercontent.apps.123-abc:/oauth2redirect?state=other&code=abc")!, state: "s"),
          .failed, "wrong state refused")
    // From RFC 7636, appendix B.
    equal(codeChallenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"), "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM", "PKCE")
    let wrong = Data(#"{"error":{"message":"INVALID_LOGIN_CREDENTIALS"}}"#.utf8)
    equal(authFailure(status: 400, body: wrong), .wrongDetails, "wrong password")
    equal(authFailure(status: 400, body: Data(#"{"error":{"message":"WEAK_PASSWORD : too short"}}"#.utf8)), .weakPassword,
          "weak password")
    check(looksLikeIdToken("aaa.bbb.ccc") && !looksLikeIdToken("not a token"), "id token shape")
}
