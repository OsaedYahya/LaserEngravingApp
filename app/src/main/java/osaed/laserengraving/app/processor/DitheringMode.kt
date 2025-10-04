package osaed.laserengraving.app.processor

enum class DitheringMode(val label: String) {
    FLOYD("Floyd–Steinberg"),
    ATKINSON("Atkinson"),
    BAYER("Ordered (Bayer)"),
    JARVIS("Jarvis"),
    STUCKI("Stucki"),
    THRESHOLD("Threshold Only");

    override fun toString(): String = label
}