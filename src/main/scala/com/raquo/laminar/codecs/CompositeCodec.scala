package com.raquo.laminar.codecs

import scala.scalajs.js
import scala.scalajs.js.|
import scala.scalajs.js.JSStringOps._

/** Such codecs are used for space-separated or comma-separated values, e.g. in the `cls` attr.
  *
  * See [[CompositeCodec.normalize]] for how values are split into items.
  *
  * This class is final because Laminar's composite key updates rely on
  * its exact splitting and joining logic in [[encode]] / [[decode]].
  */
final class CompositeCodec(separator: String) extends Codec[Iterable[String], String] {

  override def decode(domValue: String): List[String] = {
    CompositeCodec.normalize(domValue, separator)
  }

  override def encode(scalaValue: Iterable[String]): String = {
    scalaValue.mkString(separator)
  }

  /** Updates a composite value using this codec's decode and encode methods.
    *
    * Same as `encode(decode(domValue).filterNot(removeItems.contains) ++ addItems)`,
    * but in one pass, without intermediate collections.
    *
    * @param domValue raw DOM value, `()` if the attribute is not set
    * @param addItems must be normalized
    */
  private[laminar] def encodeUpdated(
    domValue: String | Unit,
    removeItems: List[String],
    addItems: List[String]
  ): String = {
    var result = ""
    var isFirst = true

    def append(item: String): Unit = {
      if (isFirst) {
        result = item
        isFirst = false
      } else {
        result = result + separator + item
      }
    }

    domValue.foreach { value =>
      if (value.nonEmpty) {
        val items = CompositeCodec.split(value, separator)
        var i = 0
        while (i < items.length) {
          val item = items(i)
          if (item.nonEmpty && !removeItems.contains(item)) {
            append(item)
          }
          i += 1
        }
      }
    }
    addItems.foreach(append)
    result
  }
}

object CompositeCodec {

  // #TODO[Perf] Consider switching `normalize` from List-s to JsArrays.
  //  - Not sure if this would win us anything because user-facing API is based on scala collections
  //  - Note that this won't work on the JVM

  // -- ASCII whitespace, as HTML defines it for space- and comma-separated tokens. --

  private val whitespaceRegex = new js.RegExp("[ \\t\\n\\f\\r]")
  private val whitespaceRunRegex = new js.RegExp("[ \\t\\n\\f\\r]+")
  private val nonSpaceWhitespaceRegex = new js.RegExp("[\\t\\n\\f\\r]")

  private def isWhitespace(ch: Char): Boolean = {
    ch == ' ' || ch == '\t' || ch == '\n' || ch == '\f' || ch == '\r'
  }

  /** The separators `" "` and `","` follow HTML's rules for space-separated and
    * comma-separated tokens:
    *  - `" "`: items are separated by any ASCII whitespace (space, tab, newline, etc.)
    *  - `","`: items are separated by commas, and ASCII whitespace around items is ignored
    *
    * Any other separator is matched exactly. Empty items are dropped.
    *
    * @param items non-normalized string with one or more items separated by `separator`
    *
    * @return individual values. Note that normalization does NOT ensure that the items are unique.
    */
  def normalize(items: String, separator: String): List[String] = {
    if (items.isEmpty) {
      Nil
    } else {
      val splitItems = split(items, separator)
      // Iterate backwards to build the List by prepending, preserving order
      var result: List[String] = Nil
      var i = splitItems.length - 1
      while (i >= 0) {
        val item = splitItems(i)
        if (item.nonEmpty) {
          result = item :: result
        }
        i -= 1
      }
      result
    }
  }

  /** Splits a non-empty `value` into items, as [[normalize]] describes.
    * The result may contain empty items.
    */
  private def split(value: String, separator: String): js.Array[String] = {
    if (separator == " ") {
      // Tabs and newlines are rare, so the regex is only used when they're present.
      // Splitting on a string is faster than on a regex in some browsers.
      if (nonSpaceWhitespaceRegex.test(value)) {
        value.jsSplit(whitespaceRunRegex)
      } else {
        splitExact(value, separator) // faster
      }
    } else if (separator == ",") {
      if (whitespaceRegex.test(value)) {
        val rawItems = value.jsSplit(separator)
        var i = 0
        while (i < rawItems.length) {
          rawItems(i) = trimWhitespace(rawItems(i))
          i += 1
        }
        rawItems
      } else {
        splitExact(value, separator) // faster
      }
    } else {
      splitExact(value, separator)
    }
  }

  private def splitExact(value: String, separator: String): js.Array[String] = {
    if (value.indexOf(separator) == -1) {
      // Fast path for the most common case: a single item, e.g. `cls := "active"`
      js.Array(value)
    } else {
      value.jsSplit(separator)
    }
  }

  /** Removes ASCII whitespace from both ends. Unlike `String.trim`, keeps other characters. */
  private def trimWhitespace(item: String): String = {
    var start = 0
    var end = item.length
    while (start < end && isWhitespace(item.charAt(start))) {
      start += 1
    }
    while (end > start && isWhitespace(item.charAt(end - 1))) {
      end -= 1
    }
    item.substring(start, end)
  }
}
