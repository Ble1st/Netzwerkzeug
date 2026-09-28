package de.ble1st.netzwerkzeug.tools.reference

import de.ble1st.netzwerkzeug.tools.net.SubnetCalculator
import kotlin.random.Random

private enum class SubnettingQuestionType { PREFIX_FOR_SUBNETS, NETWORK_ADDRESS, BROADCAST_ADDRESS, USABLE_HOSTS }

data class SubnettingQuestion(val prompt: String, val correctAnswer: String)

/**
 * Generates random subnetting practice questions at runtime rather than drawing from a fixed
 * bank — same "pure, no I/O" spirit as [CommandReferenceRepository], but a static question list
 * would be far less useful for something this combinatorial (address, prefix, and question type
 * all vary independently).
 */
class SubnettingTrainerRepository constructor(
    private val subnetCalculator: SubnetCalculator,
) {
    fun generateQuestion(): SubnettingQuestion {
        val (baseIp, basePrefix) = randomBaseNetwork()
        val info = subnetCalculator.calculate(baseIp, basePrefix) ?: return generateQuestion()

        return when (SubnettingQuestionType.entries.random()) {
            SubnettingQuestionType.NETWORK_ADDRESS -> {
                val hostIp = info.firstUsableHost ?: info.networkAddress
                SubnettingQuestion(
                    prompt = "Welche Netzadresse gehört zu $hostIp/$basePrefix?",
                    correctAnswer = info.networkAddress,
                )
            }
            SubnettingQuestionType.BROADCAST_ADDRESS -> SubnettingQuestion(
                prompt = "Wie lautet die Broadcast-Adresse von ${info.networkAddress}/$basePrefix?",
                correctAnswer = info.broadcastAddress,
            )
            SubnettingQuestionType.USABLE_HOSTS -> SubnettingQuestion(
                prompt = "Wie viele nutzbare Hostadressen hat ein /$basePrefix-Netz?",
                correctAnswer = info.usableHostCount.toString(),
            )
            SubnettingQuestionType.PREFIX_FOR_SUBNETS -> {
                val subnetsNeeded = listOf(2, 4, 8, 16, 32).random()
                val newPrefix = (basePrefix + ceilLog2(subnetsNeeded)).coerceAtMost(30)
                SubnettingQuestion(
                    prompt = "${info.networkAddress}/$basePrefix soll in mindestens $subnetsNeeded gleich große " +
                        "Subnetze geteilt werden. Welches Prefix ergibt das?",
                    correctAnswer = newPrefix.toString(),
                )
            }
        }
    }

    fun checkAnswer(question: SubnettingQuestion, userAnswer: String): Boolean =
        userAnswer.trim().equals(question.correctAnswer.trim(), ignoreCase = true)

    private fun randomBaseNetwork(): Pair<String, Int> {
        val octet1 = listOf(10, 172, 192).random()
        val octet2 = Random.nextInt(0, 256)
        val prefix = listOf(16, 20, 22, 24).random()
        return "$octet1.$octet2.0.0" to prefix
    }

    private fun ceilLog2(value: Int): Int {
        var bits = 0
        var v = 1
        while (v < value) {
            v *= 2
            bits++
        }
        return bits
    }
}
