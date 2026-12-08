package com.raquo.laminar.tests

import com.raquo.laminar
import com.raquo.laminar.modifiers.{Modifier, RenderableNode, RenderableSeq, RenderableText}
import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.utils.UnitSpec

/** Users' own collection types, and their own instances and conversions for them,
  * must not break Laminar's own conversions, in Scala 2 or Scala 3.
  */
class UserCollectionConversionSpec extends UnitSpec {

  import UserCollectionConversionSpec._

  it("strings, elements, and Seq-s still render with the user's conversion in scope (import L._)") {
    import com.raquo.laminar.api.L._
    import UserConversions._

    val el = div(
      "text",
      span("element"),
      List("seq-a", "seq-b"),
      Bag(List("bag-a", "bag-b")),
      Bag(List(span("bag-span")))
    )

    mount(el)

    expectNode(
      div.of(
        "text",
        span of "element",
        "seq-a",
        "seq-b",
        "bag-a",
        "bag-b",
        span of "bag-span"
      )
    )
  }

  it("strings, elements, and Seq-s still render with the user's conversion in scope (import api._)") {
    import com.raquo.laminar.api._
    import UserConversions._

    val el = L.div(
      "text",
      L.span("element"),
      List("seq-a", "seq-b"),
      Bag(List("bag-a", "bag-b"))
    )

    mount(el)

    expectNode(
      L.div.of(
        "text",
        L.span of "element",
        "seq-a",
        "seq-b",
        "bag-a",
        "bag-b"
      )
    )
  }

  it("collections that also have a RenderableNode / RenderableText for the whole collection") {
    import com.raquo.laminar.api.L._

    // Not ambiguous: `RenderableSeq` takes precedence, and the items are rendered one by one
    val el = div(
      NodeBag(List("node-a", "node-b")),
      TextBag(List("text-a", "text-b"))
    )

    mount(el)

    expectNode(
      div.of(
        "node-a",
        "node-b",
        "text-a",
        "text-b"
      )
    )
  }

  it("a user's RenderableText for Option is only used where a RenderableText is required") {
    import com.raquo.laminar.api.L._
    import OptionText._

    // For static children, `Option` is a collection of 0 or 1 items (`seqToModifier`
    // wins on specificity), so the user's instance is not used there.

    val some: Option[Int] = Some(1)
    val none: Option[Int] = None

    val el = div(
      some,
      none,
      Some(2),
      None,
      List(Some(3), None),
      text <-- Val(some),
      text <-- Val(none)
    )

    mount(el)

    expectNode(
      div.of(
        "1",
        "2",
        "3",
        sentinel,
        "SOME(1)",
        sentinel,
        "NONE"
      )
    )
  }
}

object UserCollectionConversionSpec {

  /** A collection with a `RenderableSeq`, and its own `RenderableNode` for the whole thing. */
  case class NodeBag[+A](items: List[A])

  object NodeBag {

    import com.raquo.laminar.api.L.{li, textToTextNode, ul}

    implicit val nodeBagRenderableSeq: RenderableSeq[NodeBag] = new RenderableSeq[NodeBag] {

      override def toSeq[A](bag: NodeBag[A]): laminar.Seq[A] = laminar.Seq.from(bag.items)

      override def foreach[A](bag: NodeBag[A])(f: A => Unit): Unit = bag.items.foreach(f)
    }

    implicit val nodeBagRenderableNode: RenderableNode[NodeBag[String]] = {
      RenderableNode((bag: NodeBag[String]) => ul(bag.items.map(li(_)): _*))
    }
  }

  /** A collection with a `RenderableSeq`, and its own `RenderableText` for the whole thing. */
  case class TextBag[+A](items: List[A])

  object TextBag {

    implicit val textBagRenderableSeq: RenderableSeq[TextBag] = new RenderableSeq[TextBag] {

      override def toSeq[A](bag: TextBag[A]): laminar.Seq[A] = laminar.Seq.from(bag.items)

      override def foreach[A](bag: TextBag[A])(f: A => Unit): Unit = bag.items.foreach(f)
    }

    implicit val textBagRenderableText: RenderableText[TextBag[String]] = {
      RenderableText[TextBag[String]](_.items.mkString("[", ",", "]"))
    }
  }

  object OptionText {

    implicit val optIntText: RenderableText[Option[Int]] = RenderableText[Option[Int]] {
      case Some(n) => s"SOME($n)"
      case None => "NONE"
    }
  }

  case class Bag[A](items: List[A])

  trait MyFoldable[F[_]] {

    def foreach[A](fa: F[A])(f: A => Unit): Unit
  }

  object UserConversions {

    implicit val bagFoldable: MyFoldable[Bag] = new MyFoldable[Bag] {
      override def foreach[A](bag: Bag[A])(f: A => Unit): Unit = bag.items.foreach(f)
    }

    // Same shape as Laminar's `seqToModifier`, with the conversion param first. In Scala 2,
    // this diverges for every `String` child if `seqToModifier` searches for its conversion
    // param before its `RenderableSeq` param.
    implicit def myFoldableToModifier[F[_], A, El <: ReactiveElement.Base](
      fa: F[A]
    )(implicit
      asModifier: A => Modifier[El],
      foldable: MyFoldable[F]
    ): Modifier[El] = {
      Modifier(el => foldable.foreach(fa)(asModifier(_).apply(el)))
    }
  }
}
