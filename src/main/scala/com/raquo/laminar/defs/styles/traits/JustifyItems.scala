package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait JustifyItems extends JustifySelf { this: StyleProp[String] =>

  /**
    * The initial value. Behaves like normal, unless combined with left, right
    * or center, e.g. legacyCenter.
    */
  lazy val legacy: StyleSetter[String, String] = this := "legacy"

  /**
    * Like left, and descendants whose justify-self is auto align left too. This
    * emulates the HTML align attribute.
    */
  lazy val legacyLeft: StyleSetter[String, String] = this := "legacy left"

  /**
    * Like right, and descendants whose justify-self is auto align right too. This
    * emulates the HTML align attribute.
    */
  lazy val legacyRight: StyleSetter[String, String] = this := "legacy right"

  /**
    * Like center, and descendants whose justify-self is auto are centered too.
    * This emulates the HTML <center> element.
    */
  lazy val legacyCenter: StyleSetter[String, String] = this := "legacy center"

}
