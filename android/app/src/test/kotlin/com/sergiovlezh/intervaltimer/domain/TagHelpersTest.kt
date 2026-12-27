package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.filterAndMatchTags
import com.sergiovlezh.intervaltimer.domain.engine.normalizeTagSearch
import com.sergiovlezh.intervaltimer.domain.engine.pickNextSemanticColor
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPES
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TagHelpersTest {

  private val esSeedLabels = mapOf(
    "group_type_exercise" to "Ejercicio",
    "group_type_warmup" to "Calentamiento",
    "group_type_stretch" to "Estiramiento",
    "group_type_superset" to "Superserie",
  )

  private fun labelOf(tag: GroupTypeDefinition): String =
    tag.defaultNameKey?.let { esSeedLabels[it] } ?: tag.name

  @Test
  fun normalizeTagSearch_stripsAccentsCaseAndWhitespace() {
    assertEquals("musculo & aerobico", normalizeTagSearch("  Músculo & Aérobico  "))
  }

  @Test
  fun filterAndMatchTags_filtersAccentInsensitivelyAndBlocksDuplicates() {
    val tags = DEFAULT_GROUP_TYPES + GroupTypeDefinition(
      id = "gt-1",
      name = "Movilidad torácica",
      colorKey = SemanticColorKey.SKY_BLUE,
    )

    val sub = filterAndMatchTags(tags, "toracica", ::labelOf)
    assertEquals(listOf("gt-1"), sub.filteredTags.map { it.id })
    assertFalse(sub.hasExactMatch)
    assertTrue(sub.canCreate)

    val exactCustom = filterAndMatchTags(tags, " movilidad TORACICA ", ::labelOf)
    assertTrue(exactCustom.hasExactMatch)
    assertFalse(exactCustom.canCreate)

    val exactSeed = filterAndMatchTags(tags, "calentamiento", ::labelOf)
    assertEquals(listOf("gt-warmup"), exactSeed.filteredTags.map { it.id })
    assertTrue(exactSeed.hasExactMatch)
    assertFalse(exactSeed.canCreate)
  }

  @Test
  fun pickNextSemanticColor_picksFirstUnusedThenLeastUsed() {
    // DEFAULT_GROUP_TYPES uses MINT_TEAL, AMBER, LAVENDER, CORAL -> next unused is SKY_BLUE
    assertEquals(SemanticColorKey.SKY_BLUE, pickNextSemanticColor(DEFAULT_GROUP_TYPES))

    val allEightPlusFirst = SemanticColorKey.entries.mapIndexed { i, key ->
      GroupTypeDefinition(id = "gt-$i", name = "T$i", colorKey = key)
    } + GroupTypeDefinition(id = "gt-extra", name = "Extra", colorKey = SemanticColorKey.MINT_TEAL)

    assertEquals(SemanticColorKey.SKY_BLUE, pickNextSemanticColor(allEightPlusFirst))
  }
}
