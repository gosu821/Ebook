package com.gosu821.ebook.update

/** Percent (0..100) of [read] out of [total] bytes; null when the size is unknown. */
fun downloadPercent(read: Long, total: Long): Int? =
    if (total <= 0) null else ((read * 100) / total).toInt().coerceIn(0, 100)
