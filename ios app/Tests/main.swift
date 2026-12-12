// Tests for the app logic (Hayz/Core), run on the Mac by ../test.sh. Most cases are copied from
// the Android tests, so both apps are held to the same rules.

import Foundation

var passed = 0
var failures: [String] = []

@MainActor
func check(_ condition: Bool, _ name: String, line: Int = #line) {
    if condition { passed += 1 } else { failures.append("line \(line): \(name)") }
}

@MainActor
func equal<T: Equatable>(_ got: T, _ expected: T, _ name: String, line: Int = #line) {
    check(got == expected, "\(name): expected \(expected), got \(got)", line: line)
}

// MARK: - Pretend parts

final class MemoryConnectionStore: ConnectionStore {
    var saved = SavedConnection()
    func read() -> SavedConnection { saved }
    func write(_ value: SavedConnection) throws { saved = value }
}

final class MemoryBox: SecretBox {
    var items: [String: String] = [:]
    var count = 0
    func seal(_ secret: String) throws -> String {
        count += 1
        items["k\(count)"] = secret
        return "k\(count)"
    }
    func open(_ sealed: String) -> String? { items[sealed] }
    func discard(_ sealed: String) { items[sealed] = nil }
}

final class CountingServer: ServerAPI, @unchecked Sendable {
    var calls: [String] = []
    var pairAnswer = PairResult.connected(token: String(repeating: "t", count: 40))
    func isHealthy(_ address: String) async -> Bool { calls.append("health \(address)"); return true }
    func pair(_ address: String, code: String) async -> PairResult { calls.append("pair \(address)"); return pairAnswer }
    func unpair(_ address: String, token: String) async -> Bool { calls.append("unpair \(address)"); return true }
}

struct SlowChat: ChatAPI {
    let seconds: Double
    func send(_ address: String, token: String, turns: [Turn], clientTime: String, requestId: String) async -> ChatResult {
        try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000))
        return .reply(text: "late", suggestions: [], provider: "fake")
    }
}

final class PretendEars: Ears {
    var on: (@MainActor (EarEvent) -> Void)?
    var opened = 0
    func listen(_ language: VoiceLanguage, on: @escaping @MainActor (EarEvent) -> Void) { opened += 1; self.on = on }
    func stop() {}
}

final class PretendMouth: Mouth {
    var said: [String] = []
    var on: (@MainActor (MouthEvent) -> Void)?
    func say(_ text: String, tag: String, on: @escaping @MainActor (MouthEvent) -> Void) { said.append(text); self.on = on }
    func stop() {}
}

func user(_ text: String, _ failure: ChatFailure? = nil) -> ChatMessage {
    ChatMessage(id: 0, role: .user, text: text, failure: failure)
}
func reply(_ text: String) -> ChatMessage { ChatMessage(id: 0, role: .assistant, text: text) }

func temporaryFolder() -> URL {
    FileManager.default.temporaryDirectory.appendingPathComponent("hayz-tests-\(UUID().uuidString)")
}

// MARK: - Tests

@MainActor
func memoryPhrases() {
    let kept = [
        "remember I park on level 3", "Remember: my locker is 14", "  REMEMBER that mum likes lilies",
        "please remember my gate code", "Pls remember this", "can you remember my size is M",
        "Hey P.A., could you please remember the date", "ok pa remember it", "Hey Hayz, remember my gate code",
        "hey haze remember the milk", "don't forget my sister's birthday is in May", "Don’t forget: bins on Monday",
        "do not forget I am allergic to nuts", "memorise this number", "My locker is 14, remember that",
        "I park on level 3. Remember it!", "My spare key is under the pot and remember this",
        "what do you remember about parking?", "do you remember my locker number", "\"remember this\"",
        "👉 remember the milk",
        "yaad rakhna mera gate code 12 hai", "Mera locker 14 hai, yaad rakho", "isko yaad rakhiye", "yad rakh lena",
        "YaadRakhna ye baat",
        "یاد رکھنا میری گاڑی تیسری منزل پر ہے", "میرا لاکر نمبر ۱۴ ہے، یاد رکھو", "یہ بات یاد رکھیں", "یادرکھنا",
        "ياد رکهو",
        "याद रखना मेरी गाड़ी तीसरी मंज़िल पर है", "मेरा लॉकर 14 है, याद रखो", "यह बात याद रखिए",
        "تذكر أن سيارتي في الطابق الثالث", "تذكّر رقم الخزانة", "تَذَكَّرْ هذا", "من فضلك تذكري موعدي",
        "رجاءً تذكر هذا", "لا تنسى عيد ميلاد أمي", "لا تنس أنني أحب القهوة", "هل تتذكر رقم الخزانة؟",
    ]
    for message in kept { check(asksToRemember(message), "should stay on the phone: \(message)") }
    let sent = [
        "", "hello", "I can't remember who wrote Hamlet, can you tell me?", "How do people remember dreams?",
        "remind me at 6 to call home", "That film was unforgettable", "mujhe 6 baje yaad dilana",
        "mujhe uski yaad aati hai", "مجھے شام چھ بجے یاد دلانا", "मुझे शाम छह बजे याद दिलाना",
        "ذكرني أن أتصل بأمي", "تذكرة السفر بكم؟", "أتذكر طفولتي أحيانا، لماذا؟",
    ]
    for message in sent { check(!asksToRemember(message), "should be sent: \(message)") }
}

@MainActor
func history() {
    equal(historyToSend([user("hi"), reply("hello"), user("bye")]),
          [Turn(role: .user, text: "hi"), Turn(role: .assistant, text: "hello"), Turn(role: .user, text: "bye")], "order")
    equal(historyToSend([user("lost", .unreachable), user("kept"), reply(""), user("last")]).map(\.text),
          ["kept", "last"], "failed and empty left out")
    var card = reply("")
    card.suggestions = [Suggestion(tool: "create_note", args: ["text": "private words"], status: .dismissed),
                        Suggestion(tool: "set_timer", args: ["seconds": "60"])]
    equal(historyToSend([user("take a note"), card, user("set an alarm")])[1].text,
          "[Card shown for: create_note, set_timer. That request is dealt with.]", "card note")
    let twenty = historyToSend((1...30).map { user("m\($0)") })
    equal(twenty.count, 20, "newest twenty")
    equal(twenty.first?.text, "m11", "first of twenty")
    let big = String(repeating: "😀", count: 4000)
    equal(historyToSend([user("old"), user(big), reply(big), user(String(repeating: "a", count: 4000))]).count, 3, "12k a")
    equal(historyToSend([user("old"), user(String(repeating: "b", count: 3990)), reply(big), user(big)]).count, 4, "12k b")
    equal(historyToSend([user("q"), reply(String(repeating: "😀", count: 4001)), user("next")])[1].text, big, "long reply cut")
    let awkward = String(repeating: "\u{1}", count: 4000)
    let few = historyToSend([user(awkward), reply(awkward), user(awkward)])
    check(chatRequestBody(few, clientTime: "2026-11-29T10:00:00+05:30", requestId: "id").count <= 64 * 1024, "64 KB")
    equal(few.last?.text, awkward, "newest kept")
    check(few.count < 3, "some dropped")
}

@MainActor
func wire() {
    let body = Data("""
    {"reply":"ok","provider":"fake","actions":[
      {"id":"a1","tool":"set_timer","args":{"seconds":300,"label":null},"status":"DONE"},
      {"id":"a2","tool":"delete_everything","args":{}},
      {"id":"a3","tool":"create_note","args":{"text":"x"}},
      {"id":"a4","tool":"open_app","args":{"name":"y"}},
      {"id":"a5","tool":"open_app","args":{"name":"z"}}]}
    """.utf8)
    if case let .reply(text, suggestions, provider)? = parseReply(body) {
        equal(text, "ok", "reply text")
        equal(provider, "fake", "provider")
        equal(suggestions.map(\.tool), ["set_timer", "create_note", "open_app"], "known tools, three at most")
        equal(suggestions[0].args, ["seconds": "300"], "number as text, null dropped")
        equal(suggestions[0].status, .waiting, "the server cannot say it was done")
    } else {
        check(false, "reply parsed")
    }
    check(parseReply(Data("nonsense".utf8)) == nil, "bad reply refused")
    check(parseReply(Data(#"{"reply":"x"}"#.utf8)) == nil, "missing fields refused")
    func refusal(_ status: Int, _ text: String) -> ChatFailure { parseRefusal(status: status, body: Data(text.utf8)) }
    equal(refusal(503, #"{"error":{"code":"provider_unavailable"}}"#), .aiNotAnswering, "unavailable")
    equal(refusal(503, #"{"error":{"code":"provider_quota"}}"#), .quota, "quota")
    equal(refusal(422, #"{"error":{"code":"provider_blocked"}}"#), .blocked, "blocked")
    equal(refusal(401, ""), .notSetUp, "401")
    equal(refusal(429, #"{"error":{"code":"rate_limited","retry_after":30}}"#), .tooMany(retryAfterSeconds: 30), "429")
    equal(refusal(429, ""), .tooMany(retryAfterSeconds: 60), "429 default")
    equal(refusal(500, "x"), .other, "500")
}

@MainActor
func addressesAndCodes() {
    equal(parseServerAddress("http://127.0.0.1:8000"), "http://127.0.0.1:8000", "local")
    equal(parseServerAddress("https://pa.example.com"), "https://pa.example.com", "https")
    equal(parseServerAddress("  HTTPS://pa.example.com:8443/pa//  "), "https://pa.example.com:8443/pa", "tidied")
    for bad in ["", "   ", "pa.example.com", "ftp://pa.example.com", "https://", "https:///path",
                "https://user:pass@pa.example.com", "https://pa.example.com?x=1", "https://pa.example.com#x",
                "https://pa example.com", "https://pa.example.com:99999", "http://pa.example.com",
                "http://192.168.1.5:8000", "http://localhost:8000", "http://127.0.0.1.example.com",
                "http://127.0.0.1@example.com", "http://example.com#127.0.0.1"] {
        check(parseServerAddress(bad) == nil, "address refused: \(bad) -> \(parseServerAddress(bad) ?? "")")
    }
    equal(cleanCode("abcd-efgh"), "ABCDEFGH", "code tidied")
    equal(cleanCode(" ab!cd efghij "), "ABCDEFGH", "code cut")
}

@MainActor
func actions() {
    let now = parseOffsetTime("2026-11-29T10:00:00+05:30")!
    func action(_ tool: String, _ args: [String: String] = [:]) -> PhoneAction? {
        phoneAction(of: Suggestion(tool: tool, args: args), now: now)
    }
    equal(action("set_timer", ["seconds": "600"]), .timer(seconds: 600, label: nil), "timer")
    for seconds in ["0", "-5", "86401", "1.5", "ten", "", "99999999999999999999"] {
        check(action("set_timer", ["seconds": seconds]) == nil, "bad timer \(seconds)")
    }
    equal(action("set_alarm", ["hour": "23", "minute": "59", "label": "bins"]), .alarm(hour: 23, minute: 59, label: "bins"), "alarm")
    check(action("set_alarm", ["hour": "24", "minute": "0"]) == nil, "bad alarm")
    equal(action("open_app", ["name": "  WhatsApp "]), .openApp(name: "WhatsApp"), "open app")
    check(action("open_app", ["name": String(repeating: "a", count: 61)]) == nil, "long name")
    check(action("open_navigation", ["destination": ""]) == nil, "no destination")
    let start = "2026-12-04T15:00:00+05:30", end = "2026-12-04T16:00:00+05:30"
    equal(action("create_calendar_event", ["title": "Meet Sam", "start": start, "end": end, "location": "Cafe"]),
          .calendarEvent(title: "Meet Sam", start: parseOffsetTime(start)!, end: parseOffsetTime(end)!, location: "Cafe"), "event")
    for (from, to) in [(end, start), (start, start), ("2026-11-29T09:00:00+05:30", end), ("2026-12-04T15:00:00", end), ("Friday", end)] {
        check(action("create_calendar_event", ["title": "x", "start": from, "end": to]) == nil, "bad event \(from) \(to)")
    }
    check(action("set_timer", ["seconds": "5", "repeat": "forever"]) == nil, "extra refused")
    check(action("delete_everything") == nil, "unknown refused")
    equal(action("create_note", ["text": " buy milk "]), .note(text: "buy milk"), "note")
    equal(action("send_sms", ["name": "Sam", "body": "on my way"]), .textMessage(name: "Sam", body: "on my way"), "sms")
    check(action("send_sms", ["name": "Sam", "body": String(repeating: "a", count: 501)]) == nil, "long sms")
    check(action("call_contact", ["name": "Sam", "number": "123"]) == nil, "number refused")
    equal(action("create_reminder", ["text": "x", "at": start]), .reminder(text: "x", at: parseOffsetTime(start)!), "reminder")
    check(action("create_reminder", ["text": "x", "at": "2026-11-29T09:00:00+05:30"]) == nil, "past reminder")
    equal(cardState(Suggestion(tool: "set_timer", args: ["seconds": "5"]), live: true, now: now), .ask, "timers on iPhone")
    equal(cardState(Suggestion(tool: "create_note", args: ["text": "x"]), live: false, now: now), .expired, "expired")
    equal(cardState(Suggestion(tool: "create_note", args: ["text": "x"]), live: true, now: now), .ask, "ask")
    equal(cardState(Suggestion(tool: "create_note", args: [:]), live: true, now: now), .unusable, "unusable")

    let apps = ["WhatsApp", "WhatsApp Business", "Maps", "Google Maps Go", "Clock", "YouTube Music", "YouTube"]
    equal(matchApp("whatsapp", apps), .one("WhatsApp"), "exact")
    equal(matchApp("You Tube", apps), .one("YouTube"), "spaces")
    equal(matchApp("whats", apps), .several, "several")
    equal(matchApp("  .. ", apps), .none, "nothing")
    equal(matchApp("घड़ी", ["घड़ी", "कैमरा"]), .one("घड़ी"), "hindi app")

    let ali = Contact(name: "Ali Khan", number: "+91 98765 43210", kind: "Mobile")
    let alia = Contact(name: "Alia Shah", number: "+91 99999 00011", kind: "Mobile")
    let mum = Contact(name: "Mum", number: "9876501234", kind: "Mobile")
    let sana = Contact(name: "Sana Ali", number: "+91 90000 00077", kind: nil)
    let urdu = Contact(name: "امی", number: "+91 90000 00088", kind: nil)
    let all = [ali, alia, mum, sana, urdu]
    equal(matchContacts("  ali   khan ", all), [ali], "full name")
    equal(matchContacts("Ali", all), [ali, sana], "whole word")
    equal(matchContacts("Sha", all), [alia], "start of word")
    equal(matchContacts("امی", all), [urdu], "urdu name")
    equal(matchContacts("han", all), [], "no guessing")
    equal(matchContacts("mum", [mum, Contact(name: "Mum", number: "+91 98765 01234", kind: nil)]), [mum], "same number once")
    equal(numberEnding("+91 98765 43210"), "10", "ending")
    equal(internationalDigits("+91 98765 43210"), "919876543210", "plus")
    equal(internationalDigits("0044 20 7946 0000"), "442079460000", "00")
    check(internationalDigits("9876501234") == nil, "no country code")
    equal(askFor(.call(name: "Sam"), nil), .needsContacts, "needs contacts")
    equal(askFor(.call(name: "Sam"), .found([])), .nobody("Sam"), "nobody")
    equal(askFor(.call(name: "Sam"), .found([ali, alia])), .several, "several people")
}

@MainActor
func words() {
    equal(counterFor(String(repeating: "a", count: 3499)), nil, "no counter")
    equal(counterFor(String(repeating: "a", count: 3500)), "3,500 / 4,000", "counter")
    equal(waitFor(59), Wait(amount: 59, unit: .seconds), "seconds")
    equal(waitFor(61), Wait(amount: 2, unit: .minutes), "minutes up")
    equal(waitFor(3601), Wait(amount: 2, unit: .hours), "hours up")
    equal(detailsOf(Suggestion(tool: "set_alarm", args: ["hour": "7", "minute": "5"])), [.words("07:05")], "alarm words")
    equal(detailsOf(Suggestion(tool: "create_calendar_event",
                               args: ["end": "2026-12-04T16:00:00+05:30", "title": "T", "start": "2026-12-04T15:00:00+05:30"])),
          [.words("T"), .words("4 Dec 2026, 15:00"), .words("4 Dec 2026, 16:00")], "event words")
    equal(spokenAnswer("Yes, please!"), .yes, "yes please")
    equal(spokenAnswer("हाँ"), .yes, "hindi yes")
    equal(spokenAnswer("ہاں"), .yes, "urdu yes")
    equal(spokenAnswer("yes but not now"), .unclear, "doubt")
    equal(spokenAnswer("nahi"), .no, "no")
    equal(takeSpoken("", "hi"), Spoken(draft: "hi", send: true), "sent at once")
    equal(takeSpoken("so ", "hi"), Spoken(draft: "so hi", send: false), "added")
    equal(readable("## Title\n- **one** *two*"), "Title one two", "readable")
    equal(speechTag(for: "hello", chosen: .urdu), "en-IN", "english voice")
    equal(speechTag(for: "नमस्ते", chosen: .english), "hi-IN", "hindi voice")
    equal(speechTag(for: "ٹھیک ہے", chosen: .english), "ur-IN", "urdu voice")
    equal(speechTag(for: "123", chosen: .arabic), "ar-SA", "chosen voice")
    let zone = TimeZone(secondsFromGMT: 19800)!
    equal(clientTimeNow(parseOffsetTime("2026-11-29T10:00:00+05:30")!, zone: zone), "2026-11-29T10:00:00+05:30", "client time")
    equal(clientTimeNow(Date(timeIntervalSince1970: 0), zone: TimeZone(secondsFromGMT: 0)!), "1970-01-01T00:00:00+00:00", "utc offset")
    equal(catMood(.offline, resting: true, aiOff: true).words, "Sleeping", "cat ai off")
    equal(catMood(.offline, resting: false, failure: .keptOnPhone).words, "I’m offline", "cat kept")
    equal(Appearance.of(nil), .dark, "the Mist look starts dark")
    equal(Appearance.of("SYSTEM"), .system, "chosen look")
    equal(BackStack().open(.chat).open(.chat).back().current, .home, "back stack")
}

@MainActor
func voice() {
    let ears = PretendEars(), mouth = PretendMouth()
    var heard: [String] = []
    let voice = Voice(ears: ears, mouth: mouth, heard: { heard.append($0) }, onChange: { _ in })
    voice.listen(.english)
    ears.on?(.heard("  "))
    check(voice.state.secondTry && voice.state.listening, "second try")
    ears.on?(.heard(""))
    equal(voice.state.problem, .notHeard, "gives up")
    voice.listen(.english)
    ears.on?(.heard("hello"))
    equal(heard, ["hello"], "heard once")
    var answers: [SpokenAnswer] = []
    voice.confirm("Do it?", .english) { answers.append($0) }
    check(!voice.state.listening, "not listening while asking")
    mouth.on?(.finished)
    check(voice.state.listening && voice.state.confirming, "listening after the question")
    ears.on?(.failed(.notHeard))
    equal(answers, [.unclear], "silence is not a yes")
    voice.leave()
    let before = ears.opened
    voice.listen(.english)
    equal(ears.opened, before, "hidden app does not listen")
}

@MainActor
func connectionAndChats() async {
    let store = MemoryConnectionStore(), box = MemoryBox(), server = CountingServer()
    let link = ConnectionRepository(store: store, box: box, api: server)
    check(await link.setUp("ABC") == .badCode && server.calls.isEmpty, "short code never sent")
    equal(await link.setUp("ABCDEFGH"), .connected(firstTime: true), "set up")
    check(link.info().setUp, "is set up")
    check(!String(describing: store.saved).contains("tttt"), "key is not in the settings")
    equal(try? await link.changeAddress("http://bad.example.com"), .invalid, "bad address")
    equal(try? await link.changeAddress("https://pa.example.com"), .changed(disconnected: .serverTold), "new address")
    equal(server.calls.last, "unpair \(onlineServerAddress)", "old server told, new one never sees the key")
    check(!link.info().setUp && box.items.isEmpty, "key forgotten")
    try? link.setAi(false)
    let calls = server.calls.count
    check(await link.checkServer() == nil, "no check with AI off")
    equal(await link.setUp("ABCDEFGH"), .failed, "no setup with AI off")
    _ = try? await link.forgetEverything()
    check(server.calls.count == calls && !link.aiOn(), "nothing sent, AI stays off")

    // Sender
    let sender = ChatSender(api: SlowChat(seconds: 5), credentials: { Credentials(address: "x", token: "y") },
                            keyRejected: { _ in }, now: { "t" }, newId: { "i" }, aiOn: { true }, timeout: 0.1)
    let started = Date()
    equal(await sender.send([user("hi")]), .failed(.aiNotAnswering), "gives up")
    check(Date().timeIntervalSince(started) < 2, "does not wait for the slow call")
    let off = ChatSender(api: SlowChat(seconds: 0), credentials: { nil }, keyRejected: { _ in },
                         now: { "t" }, newId: { "i" }, aiOn: { false })
    equal(await off.send([user("hi")]), .failed(.aiOff), "AI off")

    // Session and files
    let folder = temporaryFolder()
    defer { try? FileManager.default.removeItem(at: folder) }
    let chats = FileChatStore(folder: folder)
    var time: Int64 = 1000
    var sentTexts: [[String]] = []
    let session = ChatSession(store: chats, deliver: { messages in
        sentTexts.append(historyToSend(messages).map(\.text))
        return .reply(text: "Fake reply", suggestions: [Suggestion(tool: "create_note", args: ["text": "n"])], provider: "fake")
    }, clock: { time += 1; return time }, onChange: { _ in })
    check(session.send("too early") == nil, "nothing before load")
    session.load()
    let kept = session.send("remember my locker is 14")
    check(kept != nil && kept?.waitingFor == nil, "kept on phone")
    check(await session.deliver(kept!) == nil && sentTexts.isEmpty, "never sent")
    let next = session.send("hello")!
    check(await session.deliver(next) != nil, "delivered")
    equal(sentTexts, [["hello"]], "phone-only message left out")
    check(session.addLocal("torch on", reply: "Torch on.", suggestions: []), "command shown in the chat")
    let after = session.send("thanks")!
    check(await session.deliver(after) != nil, "delivered after a command")
    equal(sentTexts.last, ["hello", "Fake reply", "thanks"], "commands are never sent to the AI")
    let photo = Data(repeating: 7, count: 100)
    let asked = session.send("what is this?", photo: photo)!
    check(asked.messages.last?.photo == photo && asked.messages.last?.failure == nil, "a photo question is sent")
    check(await session.deliver(asked) != nil, "photo delivered")
    check(session.state.messages.first { $0.text == "what is this?" }?.photo == nil, "the photo isn't kept once answered")
    equal(session.state.conversationId, 1, "numbered")
    var ran = 0
    let answerId = session.state.messages.last!.id
    await session.answerSuggestion(answerId, 0) { _ in ran += 1; return .done }
    await session.answerSuggestion(answerId, 0) { _ in ran += 1; return .done }
    equal(ran, 1, "one yes, one action")
    let reopened = (try? FileChatStore(folder: folder).latest()) ?? nil
    equal(reopened?.messages.prefix(3).map(\.text), ["remember my locker is 14", "hello", "Fake reply"], "saved")
    equal(reopened?.messages.first?.failure, .keptOnPhone, "stays on phone after reopening")
    equal(reopened?.messages.last?.suggestions.first?.status, .done, "answer saved")
    check(session.newChat(), "new chat")
    equal(session.history()?.count, 1, "history")
    check(session.open(1), "open")
    check(session.delete(1) && session.state.messages.isEmpty, "delete showing chat")
    equal(session.history()?.count, 0, "gone")
    let waiting = session.send("left waiting")!
    equal(((try? chats.latest()) ?? nil)?.messages.last?.failure, .interrupted, "a waiting message reopens as interrupted")
    _ = session.deleteAll()
    check(await session.deliver(waiting) == nil && session.state.messages.isEmpty, "late reply dropped")

    // A damaged file is reported and never overwritten.
    try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    let broken = folder.appendingPathComponent("chats.json")
    try? Data("broken".utf8).write(to: broken)
    check(session.history() == nil, "unreadable reported")
    _ = session.send("new")
    check(session.state.unsaved, "unsaved shown")
    equal(try? String(contentsOf: broken, encoding: .utf8), "broken", "not overwritten")
    check(session.deleteAll(), "delete all still works")

    // Notes
    var shown = NotesState()
    let notes = Notes(store: FileNoteStore(folder: folder), clock: { time += 1; return time }, onChange: { shown = $0 })
    check(!notes.add("   "), "empty note refused")
    check(notes.add(" milk ") && shown.notes?.map(\.text) == ["milk"], "note saved")
    check(notes.add("eggs") && shown.notes?.first?.text == "eggs", "newest first")
    check(notes.edit(shown.notes!.last!.id, "oat milk") && shown.notes?.first?.text == "oat milk", "changed")
    check(notes.deleteAll() && shown.notes?.isEmpty == true, "all deleted")
}

/// Against a real backend with its pretend AI. test.sh starts it and passes these in.
@MainActor
func liveServer(_ address: String) async {
    let environment = ProcessInfo.processInfo.environment
    let behaviour = environment["HAYZ_BEHAVIOUR"] ?? "reply"
    if behaviour == "silent" {
        // Something accepts the connection and never answers: the server was reached.
        let started = Date()
        equal(await ChatClient(timeout: 4, connectTimeout: 1).send(
            address, token: "x", turns: [Turn(role: .user, text: "hi")], clientTime: clientTimeNow(),
            requestId: UUID().uuidString), .failed(.aiNotAnswering), "reached but silent")
        check(Date().timeIntervalSince(started) >= 3.5, "waited for the reply, not only for the connection")
        // An address that never answers at all gives up after the shorter wait.
        let again = Date()
        equal(await ChatClient(timeout: 20, connectTimeout: 1).send(
            "http://10.255.255.1:81", token: "x", turns: [Turn(role: .user, text: "hi")], clientTime: clientTimeNow(),
            requestId: UUID().uuidString), .failed(.unreachable), "never connected")
        check(Date().timeIntervalSince(again) < 5, "gave up connecting early")
        return
    }
    let code = cleanCode(environment["HAYZ_CODE"] ?? "")
    let client = ServerClient()
    check(await client.isHealthy(address), "health")
    check(await !client.isHealthy("http://127.0.0.1:9"), "nothing there")
    equal(await client.pair("http://127.0.0.1:9", code: code), .unreachable, "pair unreachable")
    equal(await ChatClient().send("http://127.0.0.1:9", token: "x", turns: [Turn(role: .user, text: "hi")],
                                  clientTime: clientTimeNow(), requestId: UUID().uuidString),
          .failed(.unreachable), "chat unreachable")
    equal(await client.pair(address, code: "ZZZZZZZZ"), .badCode, "wrong code")
    guard case let .connected(token) = await client.pair(address, code: code) else {
        check(false, "pairing with the real code")
        return
    }
    check(true, "paired")
    func ask(_ text: String, _ key: String) async -> ChatResult {
        await ChatClient().send(address, token: key, turns: [Turn(role: .user, text: text)],
                                clientTime: clientTimeNow(), requestId: UUID().uuidString.lowercased())
    }
    equal(await ask("hi", "wrong-token-wrong-token"), .failed(.notSetUp), "wrong key")
    let answer = await ask("Hello from iPhone اردو हिन्दी 😀 / \"quoted\"", token)
    switch behaviour {
    case "reply":
        if case let .reply(text, suggestions, provider) = answer {
            check(text.hasPrefix("Fake reply:") && text.contains("اردو"), "reply text: \(text)")
            check(suggestions.isEmpty && provider == "fake", "no actions")
        } else { check(false, "reply: \(answer)") }
        // The largest history the app will send is accepted by the real server.
        let long = historyToSend((1...40).map { user(String(repeating: "x", count: 590) + "\($0)") })
        let big = await ChatClient().send(address, token: token, turns: long, clientTime: clientTimeNow(),
                                          requestId: UUID().uuidString)
        if case .reply = big { check(true, "long history") } else { check(false, "long history: \(big)") }
        var limited = false
        for _ in 0..<25 where !limited {
            if case .failed(.tooMany) = await ask("again", token) { limited = true }
        }
        check(limited, "rate limit mapped")
    case "action":
        if case let .reply(_, suggestions, _) = answer {
            equal(suggestions.map(\.tool), ["set_timer"], "suggestion")
            equal(suggestions.first?.args["seconds"], "300", "seconds")
        } else { check(false, "action: \(answer)") }
    case "down": equal(answer, .failed(.aiNotAnswering), "AI down")
    case "quota": equal(answer, .failed(.quota), "quota")
    case "blocked": equal(answer, .failed(.blocked), "blocked")
    case "timeout": equal(answer, .failed(.aiNotAnswering), "AI timeout")
    default: break
    }
    check(await client.unpair(address, token: token), "unpair")
    equal(await ask("after", token), .failed(.notSetUp), "signed out")
}

if let address = ProcessInfo.processInfo.environment["HAYZ_SERVER"] {
    await liveServer(address)
} else {
    memoryPhrases()
    history()
    wire()
    addressesAndCodes()
    actions()
    words()
    voice()
    await connectionAndChats()
    offlineCommands()
    timeWords()
    repeatWords()
    remindersMemoriesLists()
    await localReplies()
    wakeAndSignIn()
}
print("\(passed) checks passed, \(failures.count) failed")
for failure in failures { print("FAILED \(failure)") }
exit(failures.isEmpty ? 0 : 1)
