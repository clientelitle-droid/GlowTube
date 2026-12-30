/*
 * Copyright (C) 2025-2026 GlowPlayer | A-EDev
 *
 * This file is part of GlowPlayer (https://github.com/GlowPlayer-Tube/GlowPlayer).
 *
 * This recommendation algorithm (GlowPlayerNeuroEngine) is the intellectual property
 * of the GlowPlayer project. Any use of this code in other projects must
 * explicitly credit "GlowPlayer Android Client" and link back to the original repository.
 */

package io.github.clientelitle.glowplayer.data.recommendation

import kotlinx.serialization.json.JsonElement

/** Everything a rank pass reads besides its candidates, as a Home snapshot stores it. */
internal data class NeuroDiagnosticState(
    val brain: JsonElement,
    val categories: NeuroCategoryStore.CategoryIndex,
    val coWatch: NeuroCoWatchStore.CoWatchIndex,
)
