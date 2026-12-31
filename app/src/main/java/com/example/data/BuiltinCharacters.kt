package com.example.data

import com.example.model.AccessoryType
import com.example.model.BodyStyle
import com.example.model.CharacterState
import com.example.model.CustomCharacterTemplate
import com.example.model.HandPropType
import com.example.model.RigView
import com.example.rig.presetFor

/** Tokoh bawaan yang dimasukkan ke asset Karakter Kustom. */
internal fun builtinCharacters(): List<CustomCharacterTemplate> = BodyStyle.entries.mapNotNull { style ->
    val preset = presetFor(style) ?: return@mapNotNull null
    val id = "builtin_${style.name.lowercase()}"
    CustomCharacterTemplate(
        id = id,
        name = style.label,
        character = CharacterState(
            id = id,
            name = style.label,
            bodyColorHex = preset.color,
            bodyStyle = style,
            view = RigView.FRONT,
            scale = 0.88f,
            accessory = AccessoryType.NONE,
            extraAccessories = emptyList(),
            handProp = HandPropType.NONE,
        ),
        createdAt = 0L,
    )
}
