package com.raquo.laminar.defs.styles.units

import com.raquo.laminar.keys.DerivedStyleBuilder

/** Grid track lists, e.g. for `gridTemplateColumns`. */
trait GridTrackList[DSP[_]] extends GridTrack[DSP] { this: DerivedStyleBuilder[DSP] =>

  /** Repeats a list of tracks. Arguments are the count and the tracks, e.g. `"3, 1fr"`
    * or `"auto-fill, minmax(10rem, 1fr)"`. Arguments are validated like [[calc]]'s,
    * which also allows line names, e.g. `"3, [col] 1fr"`.
    *
    * `gridTemplateColumns.repeat := ...` sets the whole value to one `repeat()`.
    * For lists with more tracks, set the whole value: `gridTemplateColumns := "..."`.
    *
    * @see https://developer.mozilla.org/en-US/docs/Web/CSS/repeat
    */
  lazy val repeat: DSP[String] = derivedStyle(args => s"repeat(${encodeCalcValue(args)})")
}
