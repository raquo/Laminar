package com.raquo.laminar.modifiers

import com.raquo.ew.{JsArray, JsVector}
import com.raquo.laminar

import scala.annotation.implicitNotFound
import scala.scalajs.js
import scala.scalajs.js.JSConverters.JSRichOption

/** Evidence that Laminar can iterate over a `Collection`, e.g. to render its items
  * as children, or to apply them as modifiers.
  *
  * Laminar's static contexts (element children, groups of modifiers or setters,
  * `onMountInsert`, Web Component slots) require this typeclass, so they accept
  * every [[RenderableSeq]] collection, as well as every [[RenderableOpt]] type
  * (`Option`, `js.UndefOr`) as a collection of 0 or 1 items.
  *
  * To support your own collection type: if it's a sequence of any number of items,
  * define a [[RenderableSeq]] instance for it, so that `children <--` accepts it too.
  * If it holds at most one item, like `Option`, define a [[RenderableOpt]] instance,
  * so that `child.maybe <--` and `text.maybe <--` accept it too.
  */
@implicitNotFound("Implicit instance of RenderableCollection[${Collection}] not found. To use `${Collection}`, convert it to one of the supported collections, or define an implicit RenderableSeq[${Collection}] (or, for option-like types, RenderableOpt[${Collection}]) instance for it (see \"Rendering Custom Collections\" in Laminar docs).")
trait RenderableCollection[-Collection[_]] {

  def toSeq[A](values: Collection[A]): laminar.Seq[A]

  def foreach[A](values: Collection[A])(f: A => Unit): Unit
}

/** All built-in [[RenderableSeq]] and [[RenderableOpt]] instances live here: a search
  * for `RenderableSeq[C]` sees this companion (of a parent class), but a search for
  * `RenderableCollection[C]` would not see a companion of `RenderableSeq`.
  */
object RenderableCollection extends RenderableCollectionLowPriorityImplicits {

  implicit object collectionSeqRenderable extends RenderableSeq[collection.Seq] {
    override def toSeq[A](values: collection.Seq[A]): laminar.Seq[A] = {
      laminar.Seq.from(values)
    }

    override def foreach[A](values: collection.Seq[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

  implicit object scalaArrayRenderable extends RenderableSeq[scala.Array] {
    override def toSeq[A](values: scala.Array[A]): laminar.Seq[A] = {
      laminar.Seq.from(values)
    }

    override def foreach[A](values: Array[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

  implicit object jsArrayRenderable extends RenderableSeq[JsArray] {
    override def toSeq[A](values: JsArray[A]): laminar.Seq[A] = {
      laminar.Seq.from(values)
    }

    override def foreach[A](values: JsArray[A])(f: A => Unit): Unit = {
      values.forEach(f)
    }
  }

  implicit object sjsArrayRenderable extends RenderableSeq[js.Array] {
    override def toSeq[A](values: js.Array[A]): laminar.Seq[A] = {
      laminar.Seq.from(values)
    }

    override def foreach[A](values: js.Array[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

  implicit object jsVectorRenderable extends RenderableSeq[JsVector] {
    override def toSeq[A](values: JsVector[A]): laminar.Seq[A] = {
      laminar.Seq.from(values)
    }

    override def foreach[A](values: JsVector[A])(f: A => Unit): Unit = {
      values.forEach(f)
    }
  }

  implicit object laminarSeqRenderable extends RenderableSeq[laminar.Seq] {
    override def toSeq[A](values: laminar.Seq[A]): laminar.Seq[A] = {
      values
    }

    override def foreach[A](values: laminar.Seq[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

  implicit object optionRenderable extends RenderableOpt[Option] {

    override def toJsUndefOr[A](value: Option[A]): js.UndefOr[A] = value.orUndefined
  }

}

/** For `RenderableOpt[Nothing]`, e.g. `text.maybe <-- EventStream.empty`, both built-in
  * instances match (`RenderableOpt` is contravariant). Layering this one makes `Option` win.
  */
trait RenderableCollectionLowPriorityImplicits {

  implicit object jsUndefOrRenderable extends RenderableOpt[js.UndefOr] {

    override def toJsUndefOr[A](value: js.UndefOr[A]): js.UndefOr[A] = value
  }
}
