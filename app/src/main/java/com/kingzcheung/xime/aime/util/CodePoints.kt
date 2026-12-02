package com.kingzcheung.xime.aime.util

/** 与 Python len / 切片一致：按 Unicode 码点计数（emoji 算 1）。 */
val String.cpLen: Int get() = codePointCount(0, length)

/** 前 n 个码点。 */
fun String.cpTake(n: Int): String = if (n >= cpLen) this else substring(0, offsetByCodePoints(0, n.coerceAtLeast(0)))

/** 最后一个码点（空串为 null）。 */
fun String.lastCodePoint(): Int? = if (isEmpty()) null else codePointBefore(length)
