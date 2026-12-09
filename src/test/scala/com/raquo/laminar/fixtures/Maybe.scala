package com.raquo.laminar.fixtures

import com.raquo.laminar.modifiers.RenderableOpt

import scala.scalajs.js

/** A user-defined optional type, for testing [[RenderableOpt]] support. */
sealed trait Maybe[+A]

case class Just[+A](value: A) extends Maybe[A]

case object Empty extends Maybe[Nothing]

object Maybe {

  /** In the companion, so that it's found without an import, like a user's instance. */
  implicit val maybeRenderable: RenderableOpt[Maybe] = new RenderableOpt[Maybe] {
    override def toJsUndefOr[A](value: Maybe[A]): js.UndefOr[A] = value match {
      case Just(v) => v
      case Empty => js.undefined
    }
  }
}
