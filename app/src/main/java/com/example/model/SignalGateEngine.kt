package com.example.model

/**
 * Pure, deterministic digital logic circuit engine powering the Explorer Studio Signal Gate Lab.
 * Extracted into the domain layer so every puzzle's full 8-row truth table can be verified by unit tests.
 */
enum class SignalGatePuzzle(
    val id: String,
    val title: String,
    val description: String,
    val formulaLabel: String,
    val inputALabel: String,
    val inputBLabel: String,
    val inputCLabel: String,
    val initialA: Boolean,
    val initialB: Boolean,
    val initialC: Boolean,
) {
    GLOW_LAMP_AND_NOT(
        id = "glow_lamp_and_not",
        title = "Signal Gate 1: Glow Lamp",
        description = "Power the Glow Lamp! The lamp turns ON when Lever A is ON, Lever B is ON, and Inverter C is OFF.",
        formulaLabel = "(A AND B) AND (NOT C)",
        inputALabel = "Lever A (Input 1)",
        inputBLabel = "Lever B (Input 2)",
        inputCLabel = "Inverter C (NOT Gate)",
        initialA = false,
        initialB = false,
        initialC = true,
    ),
    BRIDGE_OR_AND(
        id = "bridge_or_and",
        title = "Signal Gate 2: Drawbridge Lock",
        description = "Lower the bridge! Power flows when EITHER Switch A or Switch B is ON, AND Master Key C is ON.",
        formulaLabel = "(A OR B) AND C",
        inputALabel = "Switch A (Left Lever)",
        inputBLabel = "Switch B (Right Lever)",
        inputCLabel = "Master Key C (AND Gate)",
        initialA = false,
        initialB = false,
        initialC = false,
    ),
    BEACON_XOR_NOT(
        id = "beacon_xor_not",
        title = "Signal Gate 3: Secret Beacon",
        description = "Light the Beacon! Exactly ONE of Lever A or Lever B must be ON (XOR), AND Blocker C must be OFF.",
        formulaLabel = "(A XOR B) AND (NOT C)",
        inputALabel = "Lever A (XOR Input 1)",
        inputBLabel = "Lever B (XOR Input 2)",
        inputCLabel = "Blocker C (NOT Gate)",
        initialA = true,
        initialB = true,
        initialC = true,
    );

    fun evaluate(a: Boolean, b: Boolean, c: Boolean): Boolean = when (this) {
        GLOW_LAMP_AND_NOT -> (a && b) && !c
        BRIDGE_OR_AND -> (a || b) && c
        BEACON_XOR_NOT -> (a xor b) && !c
    }
}
