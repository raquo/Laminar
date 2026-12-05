package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait GridAutoFlow { this: StyleProp[String] =>

  /** Place items by filling each row in turn, adding new rows as needed. */
  lazy val row: StyleSetter[String, String] = this := "row"

  /** Place items by filling each column in turn, adding new columns as needed. */
  lazy val column: StyleSetter[String, String] = this := "column"

  /**
    * Like row, but fill holes earlier in the grid with smaller items that come later.
    * This can make the visual order of items differ from their DOM order.
    */
  lazy val dense: StyleSetter[String, String] = this := "dense"

  /** Same as dense. */
  lazy val rowDense: StyleSetter[String, String] = this := "row dense"

  /**
    * Like column, but fill holes earlier in the grid with smaller items that come later.
    * This can make the visual order of items differ from their DOM order.
    */
  lazy val columnDense: StyleSetter[String, String] = this := "column dense"

}
