package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ScrollbarGutter extends Auto[String] { this: StyleProp[String] =>

  /** Always reserve space for the scrollbar, even if the content does not overflow. */
  lazy val stable: StyleSetter[String, String] = this := "stable"

  /** Like stable, but reserve the same amount of space on the opposite edge too. */
  lazy val stableBothEdges: StyleSetter[String, String] = this := "stable both-edges"

}
