package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait BorderLine extends Line { this: StyleProp[String] =>

  /**
    * Like `none`, displays no border, but in tables with collapsed borders,
    * `hidden` takes precedence over any other conflicting border.
    */
  lazy val hidden: StyleSetter[String, String] = this := "hidden"

}
