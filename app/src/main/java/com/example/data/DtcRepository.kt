package com.example.data

import com.example.obd.DtcCatalog
import com.example.obd.ParsedDtcBatch
import kotlinx.coroutines.flow.Flow

/**
 * Persists DTC scan history safely across Mode 04 clears.
 * Never deletes rows; previously cleared codes that reappear are tagged "tekrar_etmis".
 */
class DtcRepository(private val dao: DtcDao) {

    fun observeAll(simulated: Boolean): Flow<List<DtcRecordEntity>> = dao.observeAll(simulated)

    /**
     * Records a Mode 03/07/0A scan batch and returns newly appearing or recurring codes
     * so the UI/service can show a notification.
     */
    suspend fun recordScan(
        batch: ParsedDtcBatch,
        simulated: Boolean,
        estimatedKm: Double?
    ): List<DtcRecordEntity> {
        val now = System.currentTimeMillis()
        val combined = linkedMapOf<String, String>()
        for (code in batch.pendingCodes) {
            combined[code.uppercase()] = "bekleyen"
        }
        for (code in batch.permanentCodes) {
            combined[code.uppercase()] = "kalici"
        }
        for (code in batch.storedCodes) {
            combined[code.uppercase()] = "kayitli"
        }

        val alertCodes = mutableListOf<DtcRecordEntity>()

        for ((code, kind) in combined) {
            val existing = dao.find(code, simulated)
            val (descTr, isKnown) = DtcCatalog.describeCode(code)

            val newStatus = when {
                existing == null -> statusForKind(kind)
                existing.status == "silinmis" -> "tekrar_etmis"
                kind == "kayitli" -> if (existing.status == "tekrar_etmis") "tekrar_etmis" else "aktif"
                kind == "kalici" -> "kalici"
                else -> existing.status
            }

            val record = DtcRecordEntity(
                code = code,
                isSimulated = simulated,
                kind = kind,
                descriptionTr = descTr,
                isKnownDescription = isKnown,
                status = newStatus,
                firstSeenMs = existing?.firstSeenMs ?: now,
                lastSeenMs = now,
                clearedAtMs = existing?.clearedAtMs,
                estimatedKm = estimatedKm ?: existing?.estimatedKm,
                freezeFrameSummary = if (kind == "kayitli") {
                    batch.freezeFrameSummary ?: existing?.freezeFrameSummary
                } else {
                    existing?.freezeFrameSummary
                }
            )
            dao.upsert(record)

            if (existing == null || existing.status == "silinmis") {
                alertCodes.add(record)
            }
        }

        return alertCodes
    }

    /**
     * Marks all erasable active/pending/recurring codes as "silinmis" without deleting history.
     * Permanent (Mode 0A) codes remain "kalici" per OBD-II specification.
     */
    suspend fun markCleared(simulated: Boolean): Int {
        val now = System.currentTimeMillis()
        val rows = dao.getAllOnce(simulated)
        var count = 0
        for (row in rows) {
            if (row.status == "aktif" || row.status == "bekleyen" || row.status == "tekrar_etmis") {
                dao.update(row.copy(status = "silinmis", clearedAtMs = now))
                count += 1
            }
        }
        return count
    }

    private fun statusForKind(kind: String): String = when (kind) {
        "kayitli" -> "aktif"
        "bekleyen" -> "bekleyen"
        "kalici" -> "kalici"
        else -> "aktif"
    }
}
