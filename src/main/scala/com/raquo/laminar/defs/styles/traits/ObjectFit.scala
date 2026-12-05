package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait ObjectFit extends None[String] { this: StyleProp[String] =>

  /**
    * The content is stretched to fill the element's box, ignoring its
    * aspect ratio.
    */
  lazy val fill: StyleSetter[String, String] = this := "fill"

  /**
    * The content is scaled to fit inside the element's box,
    * preserving its aspect ratio (letterboxed if needed).
    */
  lazy val contain: StyleSetter[String, String] = this := "contain"

  /**
    * The content is scaled to fill the element's box, preserving its
    * aspect ratio (clipped if needed).
    */
  lazy val cover: StyleSetter[String, String] = this := "cover"

  /**
    * The content is sized as if none or contain were specified,
    * whichever would result in a smaller concrete object size.
    */
  lazy val scaleDown: StyleSetter[String, String] = this := "scale-down"

}
