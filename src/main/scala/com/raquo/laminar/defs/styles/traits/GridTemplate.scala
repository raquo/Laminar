package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter
import com.raquo.laminar.defs.styles.{units => u}
import com.raquo.laminar.keys.DerivedStyleProp

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait GridTemplate extends GridTrackSize with None[String] with u.GridTrackList[DerivedStyleProp] { this: StyleProp[String] =>

  /**
    * Use the parent grid's tracks for this axis, instead of defining new ones.
    * The element must itself be an item of a grid.
    */
  lazy val subgrid: StyleSetter[String, String] = this := "subgrid"

}
