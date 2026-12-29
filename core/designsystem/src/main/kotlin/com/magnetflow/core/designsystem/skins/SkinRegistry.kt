package com.magnetflow.core.designsystem.skins

import com.magnetflow.core.designsystem.theme.AppSkin
import java.util.concurrent.CopyOnWriteArrayList

object SkinRegistry {
    private val skins = CopyOnWriteArrayList<AppSkin>(
        listOf(
            DarkroomSkin,
            OledSkin,
            EditorialSkin,
            SageSkin,
        ),
    )

    fun all(): List<AppSkin> = skins.toList()

    fun get(id: String): AppSkin =
        skins.firstOrNull { it.id == id } ?: DarkroomSkin

    fun register(skin: AppSkin) {
        val index = skins.indexOfFirst { it.id == skin.id }
        if (index >= 0) {
            skins[index] = skin
        } else {
            skins.add(skin)
        }
    }
}
