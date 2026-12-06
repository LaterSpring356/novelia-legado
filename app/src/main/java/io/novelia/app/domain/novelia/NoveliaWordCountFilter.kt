package io.novelia.app.domain.novelia

import kotlinx.serialization.Serializable

@Serializable
enum class NoveliaWordCountFilter(private val min: Int, private val maxExclusive: Int? = null) {
    Any(0),
    Under100K(0, 100_000),
    From100KTo500K(100_000, 500_000),
    From500KTo1M(500_000, 1_000_000),
    Above1M(1_000_000);

    fun matches(characters: Int?): Boolean = this == Any ||
        (characters != null && characters >= min && (maxExclusive == null || characters < maxExclusive))
}
