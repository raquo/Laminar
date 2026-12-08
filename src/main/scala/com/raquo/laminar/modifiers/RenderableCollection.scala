package com.raquo.laminar.modifiers

import com.raquo.ew.{JsArray, JsVector}
import com.raquo.laminar

import scala.annotation.implicitNotFound
import scala.scalajs.js

/** Evidence that Laminar can iterate over a `Collection`, e.g. to render its items
  * as children, or to apply them as modifiers.
  *
  * Laminar's static contexts (element children, groups of modifiers or setters,
  * `onMountInsert`, Web Component slots) require this typeclass, so they accept
  * every [[RenderableSeq]] collection, as well as `Option` and `js.UndefOr`
  * as collections of 0 or 1 items.
  *
  * To support your own collection type: if it's a sequence of any number of items,
  * define a [[RenderableSeq]] instance for it, so that `children <--` accepts it too.
  * If it holds at most one item, like `Option`, define a `RenderableCollection`.
  */
@implicitNotFound("Implicit instance of RenderableCollection[${Collection}] not found. To use `${Collection}`, convert it to one of the supported collections, or define an implicit RenderableSeq[${Collection}] (or, for option-like types, RenderableCollection[${Collection}]) instance for it (see \"Rendering Custom Collections\" in Laminar docs).")
trait RenderableCollection[-Collection[_]] {

  def toSeq[A](values: Collection[A]): laminar.Seq[A]

  def foreach[A](values: Collection[A])(f: A => Unit): Unit
}

/** All built-in [[RenderableSeq]] instances live here too: a search for
  * `RenderableSeq[C]` sees this companion (of a parent class), but a search for
  * `RenderableCollection[C]` would not see a companion of `RenderableSeq`.
  */
object RenderableCollection {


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

  implicit object optionRenderable extends RenderableCollection[Option] {
    override def toSeq[A](maybeValue: Option[A]): laminar.Seq[A] = {
      laminar.Seq.from(maybeValue.toList)
    }

    override def foreach[A](values: Option[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

  implicit object jsUndefOrRenderable extends RenderableCollection[js.UndefOr] {
    override def toSeq[A](maybeValue: js.UndefOr[A]): laminar.Seq[A] = {
      laminar.Seq.from(JsArray.fromUndefOr(maybeValue))
    }

    override def foreach[A](values: js.UndefOr[A])(f: A => Unit): Unit = {
      values.foreach(f)
    }
  }

}
