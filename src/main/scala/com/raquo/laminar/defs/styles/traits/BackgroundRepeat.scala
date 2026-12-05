package com.raquo.laminar.defs.styles.traits

import com.raquo.laminar.keys.StyleProp
import com.raquo.laminar.modifiers.SimpleKeySetter.StyleSetter

// #NOTE: GENERATED CODE
//  - This file is generated at compile time from the data in Scala DOM Types
//  - See `project/DomDefsGenerator.scala` for code generation params
//  - Contribute to https://github.com/raquo/scala-dom-types to add missing tags / attrs / props / etc.

trait BackgroundRepeat { this: StyleProp[String] =>

  /** Repeats the image in both directions. The last image is clipped if it does not fit. */
  lazy val repeat: StyleSetter[String, String] = this := "repeat"

  /** Repeats the image horizontally only. */
  lazy val repeatX: StyleSetter[String, String] = this := "repeat-x"

  /** Repeats the image vertically only. */
  lazy val repeatY: StyleSetter[String, String] = this := "repeat-y"

  /** Shows the image only once. */
  lazy val noRepeat: StyleSetter[String, String] = this := "no-repeat"

  /**
    * Repeats the image as many times as fits without clipping,
    * spreading the extra space between the images.
    */
  lazy val space: StyleSetter[String, String] = this := "space"

  /** Repeats the image as many times as fits, scaling the images to leave no gaps. */
  lazy val round: StyleSetter[String, String] = this := "round"

}
