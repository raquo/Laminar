package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter
import com.raquo.laminar.defs.styles.{units => u}
import com.raquo.laminar.keys.DerivedStyleProp

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait GridTrackSize extends Auto[String] with u.GridTrack[DerivedStyleProp] { this: StyleProp[String] =>

  /** The largest max-content size of the track's items, e.g. their text without wrapping. */
  lazy val maxContent: StyleSetter[String, String] = this := "max-content"

  /** The largest min-content size of the track's items, e.g. their longest word. */
  lazy val minContent: StyleSetter[String, String] = this := "min-content"

}
