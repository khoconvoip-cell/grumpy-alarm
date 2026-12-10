package com.grumpy.alarm

import java.util.Calendar
import java.util.Random

/**
 * The whole point of this app: the personality engine.
 * Every line the app says comes from here.
 */
object Roasts {

    val PERSONALITIES = listOf(
        "Beast Mode",        // 0 - soft but patronising
        "Passive-Aggressive", // 1 - the crowd favourite
        "Drill Sergeant"     // 2 - yelling in caps
    )

    val PERSONALITY_EMOJI = listOf("\uD83D\uDE0C", "\uD83D\uDE0F", "\uD83D\uDE24")

    private val rnd = Random()

    private fun pick(list: List<String>, seedKey: String): String {
        when {
            list.isEmpty() -> return "..."
            list.size == 1 -> return list[0]
        }
        // stable per (key, list) so the same alarm state doesn't reshuffle every redraw
        val h = (seedKey.hashCode() * 31 + list.size) and 0x7fffffff
        return list[h % list.size]
    }

    /** Shown when the alarm screen opens. */
    fun openLine(p: Int): String = when (p) {
        0 -> pick(listOf(
            "Rise and shine! The world needs you. Well. It needs someone.",
            "Good morning! You have SO much potential. Still unspent, but it's there.",
            "Hey champ! Remember when you were going to be a morning person? Us either.",
            "It's a beautiful day to be slightly less disappointing than yesterday!"
        ), "open0$p")
        1 -> pick(listOf(
            "Oh. You're awake. Shame.",
            "Look who finally joined us. The main character.",
            "Good morning. I've been ringing for a while. You clearly heard me.",
            "Congratulations on waking up. The bar was on the floor and you cleared it.",
            "Hi. Your bed and I had a talk. I won.",
            "Morning! Your phone says you have 47 things to do. You'll do 3."
        ), "open1$p")
        else -> pick(listOf(
            "ON YOUR FEET, SOLDIER! THE PILLOW IS NOT YOUR ALLY!",
            "ATTENTION! YOU ARE AWAKE! ACT LIKE IT!",
            "GET UP! THE ENEMY IS THE COVERS AND HE HAS YOU SURROUNDED!",
            "UP! UP! THE DAY HAS ALREADY STARTED WITHOUT YOU! DISGRACEFUL!"
        ), "open2$p")
    }

    /** Shown while the user is holding the dismiss button. */
    fun holdLine(p: Int, progress: Int): String = when (p) {
        1 -> pick(listOf(
            "Keep holding. You're almost functional.",
            "Don't let go. You've quit harder things than this.",
            "Almost there. Don't sneak a nap in now.",
            "Squeezing a button. Truly the peak of human achievement.",
            "This is the most commitment you've shown all week."
        ), "hold1$progress")
        0 -> pick(listOf(
            "You're doing great! Keep holding!",
            "So close! Look at you go!",
            "Almost there. Proud of you, honestly."
        ), "hold0$progress")
        else -> pick(listOf(
            "HOLD IT! HOLD IT! DO NOT BREAK FORM!",
            "STEADY! THIS IS NOT A DRILL! IT IS A BUTTON!",
            "DO NOT RELEASE! THE BED HAS NOT WON YET!",
            "HOLD! HOLD! HOLD!"
        ), "hold2$progress")
    }

    /** Random mid-alarm taunts that pop in over time. */
    fun tauntsFor(p: Int): List<String> = when (p) {
        0 -> listOf(
            "Fun fact: mornings build character. You have a lot of building to do.",
            "You've got this! ...Do you? Anyway.",
            "Hydrate! Then panic!",
            "Your dreams called. They're waiting.",
            "Stretch! It's free!",
            "Today could be the day! Probably not. But could!"
        )
        1 -> listOf(
            "I could do this all day. I literally run on a battery.",
            "Still here. Still ringing. Still judging.",
            "You set me. You chose this. Remember that.",
            "Your snooze button is a cry for help.",
            "Somewhere a rooster is doing a better job.",
            "Go on. Snooze. See what happens.",
            "I can hear your excuses forming already.",
            "This alarm will outlive your motivation."
        )
        else -> listOf(
            "THE BED IS A LIAR!",
            "FIVE MORE MINUTES IS A FICTION!",
            "THE WORLD IS NOT GOING TO SNOOZE FOR YOU!",
            "CIVILIANS ARE ALREADY AT WORK!",
            "YOUR PILLOW IS A BATTLEFIELD TRENCH! GET OUT OF IT!"
        )
    }

    fun taunt(p: Int, tick: Int): String {
        val l = tauntsFor(p)
        return l[tick % l.size]
    }

    /** Snooze attempt responses — fired at the user who taps snooze. */
    fun snoozeTaunt(p: Int, attempt: Int): String = when (p) {
        1 -> pick(listOf(
            "Snoozing. Classic.",
            "Sure. The 5 minutes that becomes 45.",
            "Of course. Go ahead. Lie to yourself.",
            "I'll be right here. Judging.",
            "Snooze: the official sport of people who don't want to."
        ), "snz$p$attempt")
        0 -> pick(listOf(
            "Okay! A little rest! Good for you!",
            "Sure thing. You deserve it. Do you?"
        ), "snz0$attempt")
        else -> pick(listOf(
            "SNOOZE?! SNOOZE IS NOT A STRATEGY!",
            "YOU SNOOZE, YOU LOSE, CIVILIAN!",
            "THE PILLOW WINS AGAIN! SHAMEFUL!"
        ), "snz2$attempt")
    }

    /** Shown on the main screen header. */
    fun headerLine(hour: Int): String = when (hour) {
        in 0..4 -> "Why are you up. Go back. Wait, no. Set an alarm first."
        in 5..8 -> "The morning is young. So are your excuses."
        in 9..11 -> "Late start? Bold. Respect it."
        in 12..16 -> "Afternoon. Time to do the thing you avoided at 9."
        in 17..20 -> "Evening. Set an alarm. Be a hero tomorrow."
        in 21..23 -> "Late. An alarm now means a fight later. Set it anyway."
        else -> "Time to sleep. Or set an alarm. Both. Probably both."
    }

    /** Shown when the user dismisses successfully. */
    fun dismissLine(p: Int): String = when (p) {
        0 -> pick(listOf("Great job! Have a lovely, productive day!", "You did it! Go be wonderful!"), "dis0")
        1 -> pick(listOf(
            "Fine. You win this round. (You won't tomorrow.)",
            "Okay. You're up. Try not to waste it.",
            "Congratulations. Now the hard part: being alive until 9."
        ), "dis1")
        else -> pick(listOf(
            "MISSION ACCOMPLISHED! NOW MOVE!",
            "YOU ARE AWAKE! THE DAY IS YOURS! TAKE IT!"
        ), "dis2")
    }

    fun snoozeLine(p: Int): String = when (p) {
        0 -> "Snoozing! Recharging!"
        1 -> "Snoozed. The lie begins."
        else -> "SNOOZED! YOU'LL REGRET THIS!"
    }

    // --- funny notification titles when the alarm fires ---
    fun notifyTitle(p: Int): String = when (p) {
        0 -> "Your friendly 5% less grumpy alarm \uD83D\uDE0C"
        1 -> "Oh, sorry, were you sleeping? \uD83D\uDE0F"
        else -> "GET UP NOW \uD83E\uDEE1"
    }

    fun formatCountdown(ms: Long): String {
        if (ms <= 0) return "now"
        val totalMin = (ms / 1000) / 60
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h > 0 -> "in ${h}h ${m}m"
            totalMin > 0 -> "in $m min"
            else -> "in <1 min"
        }
    }

    fun weekdayTimeText(a: Alarm): String {
        val cal = Calendar.getInstance()
        val now = cal.timeInMillis
        val t = a.nextTriggerMillis(now)
        val d = Calendar.getInstance().apply { timeInMillis = t }
        val days = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val isToday = d.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
        return if (a.repeatDaily) "Every day \u00b7 ${Roasts.formatCountdown(t - now)}"
        else "${if (isToday) "Today" else days[d.get(Calendar.DAY_OF_WEEK) - 1]} \u00b7 ${Roasts.formatCountdown(t - now)}"
    }
}
