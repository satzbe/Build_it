package com.example.buildit.data.health

import com.example.buildit.domain.HealthDay
import com.example.buildit.domain.HealthType
import java.time.LocalDate

/** Where health data comes from. Tests use a fake one. */
interface HealthSource {
    /** Checked before every read, because the user can remove a permission at any time. */
    suspend fun granted(): Set<HealthType>

    /** Days without any data are left out. Only [types] are read. */
    suspend fun read(from: LocalDate, to: LocalDate, types: Set<HealthType>): List<HealthDay>
}
