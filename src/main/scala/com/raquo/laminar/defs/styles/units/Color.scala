package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.StyleBuilder

// #TODO[API] Is it possible to remove the DSP type param from this trait?
//  - Probably should split the DSB trait into two? So far we never needed both in the same file.

trait Color[SSS] { this: StyleBuilder[SSS] =>

  /** @param red   0..255
    * @param green 0..255
    * @param blue  0..255
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/rgb
    */
  def rgb(red: Int, green: Int, blue: Int): SSS =
    styleSetter(s"rgb($red, $green, $blue)")


  /** @param red   0..255
    * @param green 0..255
    * @param blue  0..255
    * @param alpha 0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/rgb
    */
  def rgb(red: Int, green: Int, blue: Int, alpha: Double): SSS =
    styleSetter(s"rgb($red $green $blue${alphaSuffix(alpha)})")


  /** @param red   0..255
    * @param green 0..255
    * @param blue  0..255
    * @param alpha 0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/rgba
    */
  def rgba(red: Int, green: Int, blue: Int, alpha: Double): SSS =
    styleSetter(s"rgba($red, $green, $blue, ${alphaStr(alpha)})")


  /** @param hue        0..360
    * @param saturation 0..100
    * @param lightness  0..100
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/hsl
    */
  def hsl(hue: Double, saturation: Double, lightness: Double): SSS =
    styleSetter(s"hsl($hue, $saturation%, $lightness%)")


  /** @param hue        0..360
    * @param saturation 0..100
    * @param lightness  0..100
    * @param alpha      0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/hsl
    */
  def hsl(hue: Double, saturation: Double, lightness: Double, alpha: Double): SSS =
    styleSetter(s"hsl($hue $saturation% $lightness%${alphaSuffix(alpha)})")


  /** @param hue        0..360
    * @param saturation 0..100
    * @param lightness  0..100
    * @param alpha      0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/hsla
    */
  def hsla(hue: Double, saturation: Double, lightness: Double, alpha: Double): SSS =
    styleSetter(s"hsla($hue, $saturation%, $lightness%, ${alphaStr(alpha)})")

  /** @param lightness 0..1
    * @param chroma    0..0.4 in practice (unbounded)
    * @param hue       0..360
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/oklch
    */
  def oklch(lightness: Double, chroma: Double, hue: Double): SSS =
    styleSetter(s"oklch($lightness $chroma $hue)")


  /** @param lightness 0..1
    * @param chroma    0..0.4 in practice (unbounded)
    * @param hue       0..360
    * @param alpha     0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/oklch
    */
  def oklch(lightness: Double, chroma: Double, hue: Double, alpha: Double): SSS =
    styleSetter(s"oklch($lightness $chroma $hue${alphaSuffix(alpha)})")


  /** @param lightness 0..1
    * @param a         -0.4..0.4 in practice (green to red axis, unbounded)
    * @param b         -0.4..0.4 in practice (blue to yellow axis, unbounded)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/oklab
    */
  def oklab(lightness: Double, a: Double, b: Double): SSS =
    styleSetter(s"oklab($lightness $a $b)")


  /** @param lightness 0..1
    * @param a         -0.4..0.4 in practice (green to red axis, unbounded)
    * @param b         -0.4..0.4 in practice (blue to yellow axis, unbounded)
    * @param alpha     0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/oklab
    */
  def oklab(lightness: Double, a: Double, b: Double, alpha: Double): SSS =
    styleSetter(s"oklab($lightness $a $b${alphaSuffix(alpha)})")


  /** @param hue       0..360
    * @param whiteness 0..100
    * @param blackness 0..100
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/hwb
    */
  def hwb(hue: Double, whiteness: Double, blackness: Double): SSS =
    styleSetter(s"hwb($hue $whiteness% $blackness%)")


  /** @param hue       0..360
    * @param whiteness 0..100
    * @param blackness 0..100
    * @param alpha     0..1, indicating opacity (0 means transparent)
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/color_value/hwb
    */
  def hwb(hue: Double, whiteness: Double, blackness: Double, alpha: Double): SSS =
    styleSetter(s"hwb($hue $whiteness% $blackness%${alphaSuffix(alpha)})")

  /** Alpha in a form suitable for CSS. Snaps values within rounding error of
    * 0 or 1 to exactly 0 or 1 (this also clamps out of range values).
    */
  private def alphaStr(alpha: Double): String = {
    if (alpha < 0.000000001) {
      "0"
    } else if (alpha > 0.999999999) {
      "1"
    } else {
      alpha.toString
    }
  }

  /** ` / alpha` suffix for space-separated color functions, or nothing if opaque. */
  private def alphaSuffix(alpha: Double): String = {
    val str = alphaStr(alpha)
    if (str == "1") {
      ""
    } else {
      s" / $str"
    }
  }

}
