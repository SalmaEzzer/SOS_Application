package com.supmti.sos_application.features.emergency

import java.text.SimpleDateFormat
import java.util.Locale

// The app supports API 24. Normalize RFC 3339 fractions to milliseconds before parsing.
private val timestamp = Regex("""(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?(Z|[+-]\d{2}:\d{2})""")

internal fun epoch(value: String?): Long? {
    val (base, fraction, zone) = timestamp.matchEntire(value ?: return null)?.destructured ?: return null
    val normalized = base + "." + fraction.padEnd(3, '0').take(3) + zone
    return runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).apply {
            isLenient = false
        }.parse(normalized)?.time
    }.getOrNull()
}

internal fun ContactDto.isCurrent(now: Long): Boolean {
    val start = epoch(verifiedAt) ?: return false
    val end = epoch(validUntil) ?: return false
    return publicationStatus == "PUBLISHED" && verificationStatus == "VERIFIED" &&
        !source?.name.isNullOrBlank() && !source.authority.isNullOrBlank() &&
        start <= now && now < end
}

// Only plain digits and an optional international prefix. No service codes, pauses or extensions.
private val plainNumber = Regex("""\+?[0-9]{2,15}""")
internal fun ContactDto.dialable(now: Long): String? =
    phoneNumber?.takeIf { plainNumber.matches(it) && isCurrent(now) }

internal fun ContactDto.sameTarget(other: ContactDto): Boolean =
    id == other.id && region.id == other.region.id && city?.id == other.city?.id &&
        service.id == other.service.id && phoneNumber == other.phoneNumber &&
        source == other.source && verifiedAt == other.verifiedAt && validUntil == other.validUntil
