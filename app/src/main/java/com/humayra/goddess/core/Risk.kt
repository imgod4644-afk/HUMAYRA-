package com.humayra.goddess.core

/** প্রতিটা কাজ চালানোর আগে ঝুঁকি স্তর ঠিক হয়। */
enum class Risk(val level: Int) {
    READ(0), REVERSIBLE(1), CONFIRM(2), DOUBLE(3);

    val needsConfirm get() = level >= 2
    val needsDouble get() = level == 3
}
