package com.github.lxyan2333.bedrockminer.client.config

import fi.dy.masa.malilib.config.IConfigOptionListEntry

/** MaLiLib option-list boilerplate shared by the enums below. */
private inline fun <reified E> E.cycleIn(forward: Boolean): E where E : Enum<E> {
    val values = enumValues<E>()
    return values[(ordinal + if (forward) 1 else -1).mod(values.size)]
}

enum class ApproachMode(private val label: String) : IConfigOptionListEntry {
    VANILLA_FAST("Vanilla Fast"),
    CARPET_ACCURATE("Carpet Accurate"),
    VANILLA_ALL_DIRECTION("Vanilla All Directions");

    override fun getStringValue() = name
    override fun getDisplayName() = label
    override fun cycle(forward: Boolean): IConfigOptionListEntry = cycleIn(forward)
    override fun fromString(value: String): IConfigOptionListEntry = entries.firstOrNull { it.name == value } ?: VANILLA_FAST
}

enum class ListModeOption(private val label: String) : IConfigOptionListEntry {
    BLOCKED("Blocked"),
    ALLOWED("Allowed");

    override fun getStringValue() = name
    override fun getDisplayName() = label
    override fun cycle(forward: Boolean): IConfigOptionListEntry = cycleIn(forward)
    override fun fromString(value: String): IConfigOptionListEntry = entries.firstOrNull { it.name == value } ?: BLOCKED
}
