package app.g8se

object GamepadReport {
    const val ID = 1
    const val MEDIA_KEYS_ID = 3
    const val SIZE = 9
    const val BUTTON_A = 0x0001

    val descriptor: ByteArray =
        """
            0501 0905 a101 8501 0501 0901 a100 0930 0931 0932 0935 1500 26ff00 7508
            9504 8102 c0 0939 1500 2507 3500 463b01 6514 7504 9501 8142 7504 9501
            8101 0509 1901 2910 1500 2501 7501 9510 8102 0502 1500 26ff00 09c4 09c5
            9502 7508 8102 c0 050c 0901 a101 8503 09ea 09e9 0930 0a2302 7501 9504
            1500 2501 8102 7501 9504 8101 c0
        """.filterNot(Char::isWhitespace).chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    fun of(buttons: Int = 0, x: Int = 0x80): ByteArray =
        byteArrayOf(
            x.toByte(),
            CENTER,
            CENTER,
            CENTER,
            HAT_NEUTRAL,
            buttons.toByte(),
            (buttons shr 8).toByte(),
            0,
            0,
        )

    fun withButtons(
        payload: ByteArray,
        buttons: Int,
    ): ByteArray =
        payload.copyOf().also {
            it[5] = (it[5].toInt() or buttons).toByte()
            it[6] = (it[6].toInt() or (buttons shr 8)).toByte()
        }

    private const val CENTER = 0x80.toByte()
    private const val HAT_NEUTRAL: Byte = 0x0F
}
