package app.g8se

data class GamepadState(
    val leftX: Float = 0f,
    val leftY: Float = 0f,
    val rightX: Float = 0f,
    val rightY: Float = 0f,
    val leftTrigger: Float = 0f,
    val rightTrigger: Float = 0f,
    val hat: Int = HAT_NEUTRAL,
    val buttons: Int = 0,
) {
    fun isPressed(button: GamepadButton) = buttons and button.mask != 0

    val up get() = hat == 7 || hat in 0..1
    val right get() = hat in 1..3
    val down get() = hat in 3..5
    val left get() = hat in 5..7

    companion object {
        const val HAT_NEUTRAL = 0x0F

        fun decode(payload: ByteArray): GamepadState {
            fun unsigned(index: Int) = payload[index].toInt() and 0xFF

            fun axis(index: Int) = ((unsigned(index) - 128) / 127f).coerceIn(-1f, 1f)
            return GamepadState(
                leftX = axis(0),
                leftY = axis(1),
                rightX = axis(2),
                rightY = axis(3),
                hat = unsigned(4) and 0x0F,
                buttons = unsigned(5) or (unsigned(6) shl 8),
                rightTrigger = unsigned(7) / 255f,
                leftTrigger = unsigned(8) / 255f,
            )
        }
    }
}

enum class GamepadButton(
    val mask: Int,
    val label: String,
) {
    A(0x0001, "A"),
    B(0x0002, "B"),
    X(0x0008, "X"),
    Y(0x0010, "Y"),
    LB(0x0040, "LB"),
    RB(0x0080, "RB"),
    LT(0x0100, "LT"),
    RT(0x0200, "RT"),
    VIEW(0x0400, "View"),
    MENU(0x0800, "Menu"),
    HOME(0x1000, "Home"),
    L3(0x2000, "L3"),
    R3(0x4000, "R3"),
}
