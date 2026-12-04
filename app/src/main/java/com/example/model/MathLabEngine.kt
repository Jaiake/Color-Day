package com.example.model

import kotlin.random.Random

enum class MathTopic(val label: String, val shortLabel: String) {
    ADD_SUB("Addition & Subtraction", "Add/Sub"),
    MUL_DIV("Multiplication & Division", "Mul/Div"),
    PATTERNS("Number Patterns", "Patterns"),
    PRIMES("Prime Numbers", "Primes"),
    FRACTIONS("Fractions", "Fractions"),
    GEOMETRY("Geometry", "Geometry"),
    LOGIC("Logic Puzzles", "Logic"),
    REASONING("Math Reasoning", "Reasoning"),
}

data class MathExercise(
    val id: String,
    val topic: MathTopic,
    val difficulty: MathDifficulty,
    val prompt: String,
    val choices: List<String>? = null, // Optional multiple-choice buttons; null means direct numeric/fraction input
    val expectedAnswer: String,
    val acceptedAnswers: Set<String> = setOf(expectedAnswer),
    val hint: String,
    val explanation: String,
)

/**
 * Fully local, deterministic-capable mathematical exercise generator and validator.
 * Requires ZERO external AI services, has NO timers, NO rankings, and NO penalties.
 * Difficulty is configurable independently of age or grade level.
 */
object MathLabEngine {

    fun generateExercise(
        topic: MathTopic,
        difficulty: MathDifficulty,
        seed: Long = System.nanoTime(),
    ): MathExercise {
        val rng = Random(seed)
        val id = "${topic.name}_${difficulty.name}_${rng.nextInt(100000, 999999)}"
        return when (topic) {
            MathTopic.ADD_SUB -> generateAddSub(id, difficulty, rng)
            MathTopic.MUL_DIV -> generateMulDiv(id, difficulty, rng)
            MathTopic.PATTERNS -> generatePattern(id, difficulty, rng)
            MathTopic.PRIMES -> generatePrimes(id, difficulty, rng)
            MathTopic.FRACTIONS -> generateFractions(id, difficulty, rng)
            MathTopic.GEOMETRY -> generateGeometry(id, difficulty, rng)
            MathTopic.LOGIC -> generateLogic(id, difficulty, rng)
            MathTopic.REASONING -> generateReasoning(id, difficulty, rng)
        }
    }

    fun validateAnswer(exercise: MathExercise, userInput: String): Boolean {
        val normalized = normalize(userInput)
        if (normalized.isBlank()) return false
        return exercise.acceptedAnswers.any { normalize(it) == normalized } ||
            normalize(exercise.expectedAnswer) == normalized
    }

    /**
     * Suggests stepping up difficulty gently after 3 independent solves in a row at the current tier.
     * Always optional—children and caregivers retain full manual control.
     */
    fun shouldSuggestLevelUp(currentDifficulty: MathDifficulty, consecutiveSolvesAtCurrent: Int): Boolean {
        return currentDifficulty != MathDifficulty.MASTER && consecutiveSolvesAtCurrent >= 3
    }

    private fun normalize(raw: String): String =
        raw.trim()
            .replace(",", "")
            .replace(" ", "")
            .lowercase()

    private fun generateAddSub(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val a = rng.nextInt(12, 48)
                val b = rng.nextInt(7, 29)
                val add = rng.nextBoolean()
                if (add) {
                    val ans = a + b
                    MathExercise(
                        id = id, topic = MathTopic.ADD_SUB, difficulty = d,
                        prompt = "What is $a + $b?",
                        expectedAnswer = "$ans",
                        hint = "Try adding the tens first, then the ones: ${(a / 10) * 10} + ${(b / 10) * 10} = ${((a / 10) + (b / 10)) * 10}, plus ${a % 10} + ${b % 10}.",
                        explanation = "$a + $b = $ans. Breaking numbers into tens and ones makes mental math smooth!",
                    )
                } else {
                    val big = maxOf(a, b) + 10
                    val small = minOf(a, b)
                    val ans = big - small
                    MathExercise(
                        id = id, topic = MathTopic.ADD_SUB, difficulty = d,
                        prompt = "What is $big − $small?",
                        expectedAnswer = "$ans",
                        hint = "Count up from $small to $big, or subtract the tens first.",
                        explanation = "$big − $small = $ans because $small + $ans = $big.",
                    )
                }
            }
            MathDifficulty.CHALLENGER -> {
                val a = rng.nextInt(125, 480)
                val b = rng.nextInt(45, 215)
                val ans = a + b
                MathExercise(
                    id = id, topic = MathTopic.ADD_SUB, difficulty = d,
                    prompt = "Solve: $a + $b = ?",
                    expectedAnswer = "$ans",
                    hint = "Add hundreds (${(a / 100) * 100} + ${(b / 100) * 100}), then tens, then ones.",
                    explanation = "$a + $b = $ans.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val total = rng.nextInt(500, 980)
                val part = rng.nextInt(165, 420)
                val missing = total - part
                MathExercise(
                    id = id, topic = MathTopic.ADD_SUB, difficulty = d,
                    prompt = "Find the missing number: $part + ? = $total",
                    expectedAnswer = "$missing",
                    hint = "Use the inverse operation: subtract $part from $total.",
                    explanation = "$total − $part = $missing, so $part + $missing = $total.",
                )
            }
            MathDifficulty.MASTER -> {
                val a = rng.nextInt(320, 750)
                val b = rng.nextInt(140, 290)
                val c = rng.nextInt(80, 210)
                val ans = a - b + c
                MathExercise(
                    id = id, topic = MathTopic.ADD_SUB, difficulty = d,
                    prompt = "Evaluate carefully: $a − $b + $c = ?",
                    expectedAnswer = "$ans",
                    hint = "First compute $a − $b = ${a - b}, then add $c.",
                    explanation = "$a − $b = ${a - b}, and ${a - b} + $c = $ans.",
                )
            }
        }
    }

    private fun generateMulDiv(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val a = rng.nextInt(3, 9)
                val b = rng.nextInt(2, 8)
                val ans = a * b
                MathExercise(
                    id = id, topic = MathTopic.MUL_DIV, difficulty = d,
                    prompt = "What is $a × $b?",
                    expectedAnswer = "$ans",
                    hint = "Think of $a groups of $b (or skip-count by $b, $a times).",
                    explanation = "$a groups of $b equals $ans.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val divisor = rng.nextInt(4, 12)
                val quotient = rng.nextInt(5, 13)
                val dividend = divisor * quotient
                MathExercise(
                    id = id, topic = MathTopic.MUL_DIV, difficulty = d,
                    prompt = "What is $dividend ÷ $divisor?",
                    expectedAnswer = "$quotient",
                    hint = "Ask yourself: $divisor × ? = $dividend.",
                    explanation = "$dividend ÷ $divisor = $quotient because $divisor × $quotient = $dividend.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val a = rng.nextInt(12, 26)
                val b = rng.nextInt(6, 13)
                val ans = a * b
                MathExercise(
                    id = id, topic = MathTopic.MUL_DIV, difficulty = d,
                    prompt = "Compute: $a × $b = ?",
                    expectedAnswer = "$ans",
                    hint = "Use the distributive property: (${(a / 10) * 10} × $b) + (${a % 10} × $b).",
                    explanation = "${(a / 10) * 10} × $b = ${(a / 10) * 10 * b} and ${a % 10} × $b = ${(a % 10) * b}. Together they equal $ans!",
                )
            }
            MathDifficulty.MASTER -> {
                val b = rng.nextInt(7, 15)
                val q = rng.nextInt(14, 29)
                val rem = rng.nextInt(1, b)
                val total = b * q + rem
                MathExercise(
                    id = id, topic = MathTopic.MUL_DIV, difficulty = d,
                    prompt = "When $total is divided by $b, what is the remainder?",
                    expectedAnswer = "$rem",
                    hint = "Notice that $b × $q = ${b * q}. How far is $total from ${b * q}?",
                    explanation = "$b × $q = ${b * q}, and $total − ${b * q} = $rem. So the remainder is $rem.",
                )
            }
        }
    }

    private fun generatePattern(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val start = rng.nextInt(2, 12)
                val step = rng.nextInt(3, 8)
                val seq = List(4) { i -> start + i * step }
                val ans = start + 4 * step
                MathExercise(
                    id = id, topic = MathTopic.PATTERNS, difficulty = d,
                    prompt = "What number comes next?\n${seq.joinToString(", ")}, ?",
                    expectedAnswer = "$ans",
                    hint = "Check how much is added each time: ${seq[1]} − ${seq[0]} = $step.",
                    explanation = "This pattern adds $step every step: ${seq.last()} + $step = $ans.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val start = rng.nextInt(2, 6)
                val mult = rng.nextInt(2, 4)
                val seq = listOf(start, start * mult, start * mult * mult, start * mult * mult * mult)
                val ans = seq.last() * mult
                MathExercise(
                    id = id, topic = MathTopic.PATTERNS, difficulty = d,
                    prompt = "Find the next term in this growth pattern:\n${seq.joinToString(", ")}, ?",
                    expectedAnswer = "$ans",
                    hint = "Instead of adding the same number, try multiplying each term by $mult.",
                    explanation = "Each term is multiplied by $mult: ${seq.last()} × $mult = $ans.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                // Growing difference (triangular / quadratic) pattern
                val start = rng.nextInt(2, 9)
                val s1 = start
                val s2 = s1 + 2
                val s3 = s2 + 4
                val s4 = s3 + 6
                val s5 = s4 + 8
                val ans = s5 + 10
                MathExercise(
                    id = id, topic = MathTopic.PATTERNS, difficulty = d,
                    prompt = "Look at the differences between numbers:\n$s1, $s2, $s3, $s4, $s5, ?",
                    expectedAnswer = "$ans",
                    hint = "The jumps are +2, +4, +6, +8... what should the next jump be?",
                    explanation = "The jump grows by +2 each step, so the next jump is +10: $s5 + 10 = $ans.",
                )
            }
            MathDifficulty.MASTER -> {
                // Custom Fibonacci-style additive recurrence
                val a = rng.nextInt(2, 6)
                val b = rng.nextInt(3, 8)
                val c = a + b
                val dVal = b + c
                val eVal = c + dVal
                val ans = dVal + eVal
                MathExercise(
                    id = id, topic = MathTopic.PATTERNS, difficulty = d,
                    prompt = "Fibonacci-style discovery! What comes next?\n$a, $b, $c, $dVal, $eVal, ?",
                    expectedAnswer = "$ans",
                    hint = "Try adding two neighboring numbers together to get the next one!",
                    explanation = "Each number equals the sum of the two before it: $dVal + $eVal = $ans.",
                )
            }
        }
    }

    private fun generatePrimes(id: String, d: MathDifficulty, rng: Random): MathExercise {
        val primes = listOf(2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37, 41, 43, 47, 53, 59, 61, 67, 71, 73, 79, 83, 89, 97)
        val composites = listOf(9, 15, 21, 25, 27, 33, 35, 39, 45, 49, 51, 55, 57, 63, 65, 69, 75, 77, 81, 85, 87, 91, 93)
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val p = primes.filter { it in 5..23 }.random(rng)
                val distractors = composites.filter { it in 9..27 }.shuffled(rng).take(3)
                val choices = (distractors + p).shuffled(rng).map { "$it" }
                MathExercise(
                    id = id, topic = MathTopic.PRIMES, difficulty = d,
                    prompt = "Which of these numbers is a PRIME number (divisible only by 1 and itself)?",
                    choices = choices,
                    expectedAnswer = "$p",
                    hint = "Check if any choice can be divided evenly by 3 or 5.",
                    explanation = "$p has only two factors: 1 and $p. All the other choices can be split into smaller equal groups!",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val idx = rng.nextInt(5, 14)
                val base = primes[idx]
                val nextPrime = primes[idx + 1]
                MathExercise(
                    id = id, topic = MathTopic.PRIMES, difficulty = d,
                    prompt = "What is the very next prime number after $base?",
                    expectedAnswer = "$nextPrime",
                    hint = "Check odd numbers greater than $base and test if 3, 5, or 7 divides them.",
                    explanation = "The next number after $base with no factors other than 1 and itself is $nextPrime.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val p1 = listOf(3, 5, 7).random(rng)
                val p2 = listOf(11, 13, 17).random(rng)
                val product = p1 * p2
                MathExercise(
                    id = id, topic = MathTopic.PRIMES, difficulty = d,
                    prompt = "$product is the product of two prime numbers. One of them is $p1. What is the other prime factor?",
                    expectedAnswer = "$p2",
                    hint = "Divide $product by $p1.",
                    explanation = "$p1 × $p2 = $product, and both $p1 and $p2 are prime numbers!",
                )
            }
            MathDifficulty.MASTER -> {
                val p = primes.filter { it in 41..89 }.random(rng)
                val comps = listOf(51, 57, 87, 91, 77, 69).shuffled(rng).take(3)
                val choices = (comps + p).shuffled(rng).map { "$it" }
                MathExercise(
                    id = id, topic = MathTopic.PRIMES, difficulty = d,
                    prompt = "Watch out for tricky odd composites! Which number is truly PRIME?",
                    choices = choices,
                    expectedAnswer = "$p",
                    hint = "Test divisibility by 3 (sum of digits) and by 7!",
                    explanation = "$p is prime! Many odd-looking numbers like 51 (3×17), 57 (3×19), 87 (3×29), and 91 (7×13) are actually composite.",
                )
            }
        }
    }

    private fun generateFractions(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val denom = listOf(2, 4, 5, 3).random(rng)
                val whole = denom * rng.nextInt(3, 9)
                val ans = whole / denom
                MathExercise(
                    id = id, topic = MathTopic.FRACTIONS, difficulty = d,
                    prompt = "What is 1/$denom of $whole?",
                    expectedAnswer = "$ans",
                    hint = "Split $whole into $denom equal groups ($whole ÷ $denom).",
                    explanation = "1/$denom of $whole is $whole ÷ $denom = $ans.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val denom = listOf(4, 5, 6, 8).random(rng)
                val num = rng.nextInt(2, denom)
                val whole = denom * rng.nextInt(3, 8)
                val ans = (whole / denom) * num
                MathExercise(
                    id = id, topic = MathTopic.FRACTIONS, difficulty = d,
                    prompt = "What is $num/$denom of $whole?",
                    expectedAnswer = "$ans",
                    hint = "First find 1/$denom of $whole (= ${whole / denom}), then multiply by $num.",
                    explanation = "1/$denom of $whole is ${whole / denom}. Multiplying by $num gives $ans.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val presets = listOf(
                    Triple("1/2 + 1/4", "3/4", "Rewrite 1/2 as 2/4. Then 2/4 + 1/4 = 3/4."),
                    Triple("1/3 + 1/6", "1/2", "Rewrite 1/3 as 2/6. Then 2/6 + 1/6 = 3/6, which simplifies to 1/2."),
                    Triple("3/4 − 1/8", "5/8", "Rewrite 3/4 as 6/8. Then 6/8 − 1/8 = 5/8."),
                    Triple("2/5 + 3/10", "7/10", "Rewrite 2/5 as 4/10. Then 4/10 + 3/10 = 7/10."),
                )
                val pick = presets.random(rng)
                val choices = listOf(pick.second, "2/3", "5/6", "3/8").distinct().take(4).shuffled(rng)
                MathExercise(
                    id = id, topic = MathTopic.FRACTIONS, difficulty = d,
                    prompt = "Calculate in simplest form: ${pick.first} = ?",
                    choices = choices,
                    expectedAnswer = pick.second,
                    acceptedAnswers = setOf(pick.second, if (pick.second == "1/2") "3/6" else pick.second),
                    hint = "Find a common denominator so both fractions have equal-sized pieces.",
                    explanation = pick.third,
                )
            }
            MathDifficulty.MASTER -> {
                val presets = listOf(
                    Triple("Which fraction is GREATER: 5/8 or 2/3?", "2/3", "With common denominator 24: 5/8 = 15/24 and 2/3 = 16/24, so 2/3 is greater!"),
                    Triple("Which fraction is GREATER: 4/7 or 3/5?", "3/5", "With common denominator 35: 4/7 = 20/35 and 3/5 = 21/35, so 3/5 is greater!"),
                    Triple("Which fraction is GREATER: 5/6 or 7/9?", "5/6", "With common denominator 18: 5/6 = 15/18 and 7/9 = 14/18, so 5/6 is greater!"),
                )
                val pick = presets.random(rng)
                val options = if (pick.first.contains("5/8")) listOf("5/8", "2/3", "They are equal")
                else if (pick.first.contains("4/7")) listOf("4/7", "3/5", "They are equal")
                else listOf("5/6", "7/9", "They are equal")
                MathExercise(
                    id = id, topic = MathTopic.FRACTIONS, difficulty = d,
                    prompt = pick.first,
                    choices = options,
                    expectedAnswer = pick.second,
                    hint = "Compare both fractions using a common denominator or cross-multiplication.",
                    explanation = pick.third,
                )
            }
        }
    }

    private fun generateGeometry(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val w = rng.nextInt(4, 10)
                val h = rng.nextInt(3, 8)
                val perimeter = 2 * (w + h)
                MathExercise(
                    id = id, topic = MathTopic.GEOMETRY, difficulty = d,
                    prompt = "A rectangular garden plot is $w blocks wide and $h blocks long. What is its PERIMETER (total distance around the outside)?",
                    expectedAnswer = "$perimeter",
                    hint = "Add all 4 sides: $w + $h + $w + $h.",
                    explanation = "Perimeter = 2 × ($w + $h) = $perimeter blocks.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val w = rng.nextInt(6, 14)
                val h = rng.nextInt(4, 11)
                val area = w * h
                MathExercise(
                    id = id, topic = MathTopic.GEOMETRY, difficulty = d,
                    prompt = "You are tiling a rectangular room that is $w units by $h units. How many 1×1 square tiles cover the AREA?",
                    expectedAnswer = "$area",
                    hint = "Area of a rectangle = width × length.",
                    explanation = "$w × $h = $area square units.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val base = rng.nextInt(4, 12) * 2
                val height = rng.nextInt(5, 13)
                val area = (base * height) / 2
                MathExercise(
                    id = id, topic = MathTopic.GEOMETRY, difficulty = d,
                    prompt = "A triangle has base $base cm and height $height cm. What is its AREA in square cm?",
                    expectedAnswer = "$area",
                    hint = "A triangle is half of a rectangle: Area = (base × height) ÷ 2.",
                    explanation = "($base × $height) ÷ 2 = ${base * height} ÷ 2 = $area square cm.",
                )
            }
            MathDifficulty.MASTER -> {
                val a1 = rng.nextInt(35, 75)
                val a2 = rng.nextInt(40, 75)
                val a3 = 180 - a1 - a2
                MathExercise(
                    id = id, topic = MathTopic.GEOMETRY, difficulty = d,
                    prompt = "Two interior angles of a triangle measure $a1° and $a2°. What is the third angle (in degrees)?",
                    expectedAnswer = "$a3",
                    acceptedAnswers = setOf("$a3", "${a3}°"),
                    hint = "The three interior angles of every flat triangle always add up to 180°.",
                    explanation = "180 − ($a1 + $a2) = 180 − ${a1 + a2} = $a3°.",
                )
            }
        }
    }

    private fun generateLogic(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val x = rng.nextInt(4, 12)
                val total = x * 2 + 3
                MathExercise(
                    id = id, topic = MathTopic.LOGIC, difficulty = d,
                    prompt = "Mystery Cube: Two identical mystery cubes plus 3 unit blocks balance with $total unit blocks. How heavy is ONE mystery cube?",
                    expectedAnswer = "$x",
                    hint = "First take 3 away from $total (= ${total - 3}), then split equally into 2.",
                    explanation = "$total − 3 = ${total - 3}, and ${total - 3} ÷ 2 = $x.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val presets = listOf(
                    Triple(
                        "Three explorers—Maya, Leo, and Sam—stand in line. Maya is NOT first. Sam is right behind Leo. Who is FIRST in line?",
                        "Leo",
                        listOf("Maya", "Leo", "Sam"),
                    ),
                    Triple(
                        "Four flags hang left to right: Blue, Gold, Green, Red. Gold is left of Green. Red is at the far right. Blue is NOT first. Which flag is FIRST?",
                        "Gold",
                        listOf("Blue", "Gold", "Green", "Red"),
                    ),
                )
                val p = presets.random(rng)
                MathExercise(
                    id = id, topic = MathTopic.LOGIC, difficulty = d,
                    prompt = p.first,
                    choices = p.third,
                    expectedAnswer = p.second,
                    hint = "Use process of elimination—cross out anyone who cannot be first.",
                    explanation = "Eliminating impossible positions shows ${p.second} must be first!",
                )
            }
            MathDifficulty.PROFESSOR -> {
                val a = rng.nextInt(5, 11)
                val b = rng.nextInt(3, 9)
                val sum = a + b
                val eq2 = a + a + b
                MathExercise(
                    id = id, topic = MathTopic.LOGIC, difficulty = d,
                    prompt = "Balance Puzzle:\n▲ + ● = $sum\n▲ + ▲ + ● = $eq2\nWhat number does ▲ stand for?",
                    expectedAnswer = "$a",
                    hint = "Notice the second line has one extra ▲ compared to the first line!",
                    explanation = "Subtracting the first equation from the second gives ▲ = $eq2 − $sum = $a.",
                )
            }
            MathDifficulty.MASTER -> {
                val both = rng.nextInt(4, 9)
                val soccerOnly = rng.nextInt(5, 11)
                val mathOnly = rng.nextInt(6, 12)
                val soccerTotal = soccerOnly + both
                val mathTotal = mathOnly + both
                val totalStudents = soccerOnly + mathOnly + both
                MathExercise(
                    id = id, topic = MathTopic.LOGIC, difficulty = d,
                    prompt = "Venn Clue: In a club, $soccerTotal kids play soccer, $mathTotal kids love math club, and $both kids do BOTH. How many kids are in the club altogether?",
                    expectedAnswer = "$totalStudents",
                    hint = "If you add $soccerTotal + $mathTotal, the $both kids who do both get counted twice—so subtract $both once!",
                    explanation = "Inclusion-exclusion: $soccerTotal + $mathTotal − $both = $totalStudents kids.",
                )
            }
        }
    }

    private fun generateReasoning(id: String, d: MathDifficulty, rng: Random): MathExercise {
        return when (d) {
            MathDifficulty.EXPLORER -> {
                val packs = rng.nextInt(3, 7)
                val perPack = rng.nextInt(4, 9)
                val extra = rng.nextInt(2, 6)
                val total = packs * perPack + extra
                MathExercise(
                    id = id, topic = MathTopic.REASONING, difficulty = d,
                    prompt = "You gather $packs stacks of $perPack wooden planks, plus $extra extra planks. How many planks do you have in total?",
                    expectedAnswer = "$total",
                    hint = "Multiply $packs × $perPack first, then add $extra.",
                    explanation = "$packs × $perPack = ${packs * perPack}, and ${packs * perPack} + $extra = $total planks.",
                )
            }
            MathDifficulty.CHALLENGER -> {
                val x = rng.nextInt(4, 12)
                val doubledPlusFour = x * 2 + 4
                MathExercise(
                    id = id, topic = MathTopic.REASONING, difficulty = d,
                    prompt = "I'm thinking of a number. When I double it and add 4, I get $doubledPlusFour. What was my starting number?",
                    expectedAnswer = "$x",
                    hint = "Work backwards! First undo +4, then undo doubling (÷ 2).",
                    explanation = "$doubledPlusFour − 4 = ${doubledPlusFour - 4}, and ${doubledPlusFour - 4} ÷ 2 = $x.",
                )
            }
            MathDifficulty.PROFESSOR -> {
                // Handshake / round-robin soccer matches reasoning
                val teams = rng.nextInt(4, 7)
                val matches = teams * (teams - 1) / 2
                MathExercise(
                    id = id, topic = MathTopic.REASONING, difficulty = d,
                    prompt = "In a friendly soccer tournament, $teams teams each play every other team exactly ONCE. How many total matches are played?",
                    expectedAnswer = "$matches",
                    hint = "Each of the $teams teams plays ${teams - 1} other teams, and each match involves 2 teams so divide by 2.",
                    explanation = "($teams × ${teams - 1}) ÷ 2 = $matches matches!",
                )
            }
            MathDifficulty.MASTER -> {
                // Gauss sum discovery
                val n = listOf(10, 12, 20).random(rng)
                val sum = n * (n + 1) / 2
                MathExercise(
                    id = id, topic = MathTopic.REASONING, difficulty = d,
                    prompt = "Young Gauss Challenge: What is the sum of all whole numbers from 1 to $n (1 + 2 + 3 + ... + $n)?",
                    expectedAnswer = "$sum",
                    hint = "Pair the first and last numbers: (1 + $n) = ${n + 1}, (2 + ${n - 1}) = ${n + 1}. How many pairs are there?",
                    explanation = "There are ${n / 2} pairs that each sum to ${n + 1}, giving ${n / 2} × ${n + 1} = $sum!",
                )
            }
        }
    }
}
