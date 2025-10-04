package osaed.laserengraving.app
enum class BayerMatrixSize(val size: Int) {
    MATRIX_2x2(2),
    MATRIX_4x4(4),
    MATRIX_8x8(8),
    MATRIX_16x16(16);

    override fun toString(): String = "${size}x$size"
}
