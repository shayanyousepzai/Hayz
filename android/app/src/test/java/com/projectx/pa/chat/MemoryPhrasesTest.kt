package com.projectx.pa.chat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Memory requests stay on the phone in all five languages (D-013, D-015, D-046). */
class MemoryPhrasesTest {

    private fun kept(vararg messages: String) {
        for (message in messages) assertTrue(message, asksToRemember(message))
    }

    private fun sent(vararg messages: String) {
        for (message in messages) assertFalse(message, asksToRemember(message))
    }

    @Test
    fun englishRequestsToRememberAreKept() = kept(
        "remember I park on level 3",
        "Remember: my locker is 14",
        "  REMEMBER that mum likes lilies",
        "please remember my gate code",
        "Pls remember this",
        "can you remember my size is M",
        "Hey P.A., could you please remember the date",
        "ok pa remember it",
        "Hey Hayz, remember my gate code",
        "hey haze remember the milk",
        "don't forget my sister's birthday is in May",
        "Don’t forget: bins on Monday",
        "do not forget I am allergic to nuts",
        "memorise this number",
        "My locker is 14, remember that",
        "I park on level 3. Remember it!",
        "My spare key is under the pot and remember this",
        "what do you remember about parking?",
        "do you remember my locker number",
        "\"remember this\"",
        "👉 remember the milk",
    )

    @Test
    fun hinglishRequestsAreKeptWhereverThePhraseComes() = kept(
        "yaad rakhna mera gate code 12 hai",
        "Mera locker 14 hai, yaad rakho",
        "isko yaad rakhiye",
        "yad rakh lena",
        "YaadRakhna ye baat",
    )

    @Test
    fun urduRequestsAreKept() = kept(
        "یاد رکھنا میری گاڑی تیسری منزل پر ہے",
        "میرا لاکر نمبر ۱۴ ہے، یاد رکھو",
        "یہ بات یاد رکھیں",
        "یادرکھنا",
        // Typed with the Arabic forms of the same letters.
        "ياد رکهو",
    )

    @Test
    fun hindiRequestsAreKept() = kept(
        "याद रखना मेरी गाड़ी तीसरी मंज़िल पर है",
        "मेरा लॉकर 14 है, याद रखो",
        "यह बात याद रखिए",
    )

    @Test
    fun arabicRequestsAreKept() = kept(
        "تذكر أن سيارتي في الطابق الثالث",
        "تذكّر رقم الخزانة",
        "تَذَكَّرْ هذا",
        "من فضلك تذكري موعدي",
        "رجاءً تذكر هذا",
        "لا تنسى عيد ميلاد أمي",
        "لا تنس أنني أحب القهوة",
        "هل تتذكر رقم الخزانة؟",
    )

    @Test
    fun ordinaryMessagesAreStillSent() = sent(
        "",
        "hello",
        "I can't remember who wrote Hamlet, can you tell me?",
        "How do people remember dreams?",
        "remind me at 6 to call home",
        "That film was unforgettable",
        "mujhe 6 baje yaad dilana",
        "mujhe uski yaad aati hai",
        "مجھے شام چھ بجے یاد دلانا",
        "मुझे शाम छह बजे याद दिलाना",
        "ذكرني أن أتصل بأمي",
        "تذكرة السفر بكم؟",
        "أتذكر طفولتي أحيانا، لماذا؟",
    )
}
