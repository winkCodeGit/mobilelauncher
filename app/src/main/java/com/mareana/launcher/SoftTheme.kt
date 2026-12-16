package com.mareana.launcher

/** Colour sets taken from avengers-launcher/soft.html (Frost, Sand, Mint, Graphite). */
enum class SoftTheme(
    val label: String, val description: String, val dark: Boolean,
    bg: Long, s1: Long, s2: Long, ink: Long, mu: Long, dk: Long, dk2: Long, ne: Long, ne2: Long
) {
    FROST("Frost", "Cool grey + blue neon", false, 0xE3E5EA, 0xB9BDC8, 0xFFFFFF, 0x0F1222, 0x8A8FA0, 0x0B0E22, 0x171C3A, 0x4AA8FF, 0x9AD2FF),
    SAND("Sand", "Warm cream + amber glow", false, 0xECE3D6, 0xC9BBA6, 0xFFFAF1, 0x2A1D10, 0x9A8A76, 0x2A1A10, 0x4A2E1B, 0xFF9A3D, 0xFFD09A),
    MINT("Mint", "Soft green + mint glow", false, 0xDFEAE5, 0xB3C6BD, 0xFFFFFF, 0x0C2A22, 0x74918A, 0x07241C, 0x12453A, 0x2DE2B0, 0xA2F5DC),
    GRAPHITE("Graphite", "Dark soft-touch + cyan", true, 0x262A33, 0x15171D, 0x363B47, 0xEEF0F6, 0x8B91A3, 0x0A0C14, 0x161A2C, 0x5CC8FF, 0xB4E6FF);

    val bg = bg.opaque(); val s1 = s1.opaque(); val s2 = s2.opaque(); val ink = ink.opaque(); val mu = mu.opaque()
    val dk = dk.opaque(); val dk2 = dk2.opaque(); val ne = ne.opaque(); val ne2 = ne2.opaque()
}

private fun Long.opaque(): Int = (0xFF000000L or this).toInt()
