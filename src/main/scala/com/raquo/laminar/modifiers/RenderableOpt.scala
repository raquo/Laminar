package com.raquo.laminar.modifiers

import com.raquo.ew.JsArray
import com.raquo.laminar

import scala.annotation.implicitNotFound
import scala.scalajs.js

/** Evidence that `Opt` is an optional value type, like `Option`, holding 0 or 1 items.
  *
  * `child.maybe <--` and `text.maybe <--` accept any such type, and every context
  * that accepts a [[RenderableCollection]] accepts it too, as a collection of 0 or 1
  * items. `children <--` does not accept it: use `child.maybe <--` instead.
  *
  * Built-in instances (`Option`, `js.UndefOr`) live in [[RenderableCollection]]'s
  * companion object. To support your own optional type, define a `RenderableOpt`
  * instance for it, implementing `toJsUndefOr`. The other methods are derived from
  * it, using `js.UndefOr`'s inlined ops. Override them if your type can do better.
  *
  * A value that is itself `undefined`, e.g. `Some(())`, counts as empty.
  */
@implicitNotFound("Implicit instance of RenderableOpt[${Opt}] not found. To use `${Opt}` as an optional value, convert it to Option or js.UndefOr, or define an implicit RenderableOpt[${Opt}] instance for it (see \"Rendering Custom Collections\" in Laminar docs).")
trait RenderableOpt[-Opt[_]] extends RenderableCollection[Opt] {

  def toJsUndefOr[A](value: Opt[A]): js.UndefOr[A]

  override def toSeq[A](value: Opt[A]): laminar.Seq[A] = {
    laminar.Seq.from(JsArray.fromUndefOr(toJsUndefOr(value)))
  }

  def fold[A, B](value: Opt[A])(ifEmpty: => B)(f: A => B): B = {
    toJsUndefOr(value).fold(ifEmpty)(f)
  }

  override def foreach[A](value: Opt[A])(f: A => Unit): Unit = {
    toJsUndefOr(value).foreach(f)
  }
}
