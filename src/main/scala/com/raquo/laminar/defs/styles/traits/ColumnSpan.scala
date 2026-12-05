package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ColumnSpan[V] extends None[V] { this: StyleProp[V] =>

  /**
    * The element spans across all columns. Content in the normal flow that
    * appears before the element is automatically balanced across all columns
    * before the element appears.
    */
  lazy val all: StyleSetter[V, String] = styleSetter("all")

}
