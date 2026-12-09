package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.{Empty, Just, Maybe}
import com.raquo.laminar.modifiers.{RenderableNode, RenderableText}
import com.raquo.laminar.utils.UnitSpec

import scala.concurrent.Future
import scala.language.implicitConversions
import scala.scalajs.concurrent.JSExecutionContext.Implicits.queue
import scala.scalajs.js

/** Which values `child <--`, `child.maybe <--`, `text <--`, `text.maybe <--`, and
  * `children <--` accept, on both Scala 2.13 and 3. These tests only check that the
  * code compiles (or doesn't); rendering is tested in the other specs.
  *
  * Cases that compile on only one Scala version are not listed here.
  */
class ReceiverCompileSpec extends UnitSpec {

  private val ev: EventStream[Int] = EventStream.empty

  case class Comp(el: Div)

  implicit val compRenderable: RenderableNode[Comp] = RenderableNode(_.el)

  class Foo(val label: String)

  implicit def fooToDiv(foo: Foo): Div = div(foo.label)

  case class Celsius(v: Double)

  implicit val celsiusRenderable: RenderableText[Celsius] = RenderableText(c => s"${c.v}C")

  it("child <-- compiles: Element, inline") {
    div(child <-- ev.map(_ => div()))
  }

  it("child <-- compiles: Element, typed source") {
    val s: EventStream[Div] = ev.map(_ => div())
    div(child <-- s)
  }

  it("child <-- compiles: Component with RenderableNode, inline") {
    div(child <-- ev.map(_ => Comp(div())))
  }

  it("child <-- compiles: Component with RenderableNode, typed source") {
    val s: EventStream[Comp] = ev.map(_ => Comp(div()))
    div(child <-- s)
  }

  it("child <-- compiles: String, inline") {
    div(child <-- ev.map(i => s"text-$i"))
  }

  it("child <-- compiles: Int, inline") {
    div(child <-- ev.map(i => i))
  }

  it("child <-- compiles: Mixed element / string, inline") {
    div(
      child <-- ev.map { i =>
        if (i > 0) {
          div()
        } else {
          "text"
        }
      }
    )
  }

  it("child <-- compiles: Mixed element / component, inline") {
    div(
      child <-- ev.map { i =>
        if (i > 0) {
          div()
        } else {
          Comp(div())
        }
      }
    )
  }

  it("child <-- compiles: User conversion Foo => Div, inline") {
    div(child <-- ev.map(i => new Foo(s"foo-$i")))
  }

  it("child <-- compiles: Mixed Foo / string, inline") {
    div(
      child <-- ev.map { i =>
        if (i > 0) {
          new Foo("foo")
        } else {
          "text"
        }
      }
    )
  }

  it("child <-- compiles: EventStream.empty") {
    div(child <-- EventStream.empty)
  }

  it("child <-- compiles: Val(div())") {
    div(child <-- Val(div()))
  }

  it("child <-- compiles: TextNode, typed source") {
    val s: EventStream[TextNode] = ev.map(_ => new TextNode("a"))
    div(child <-- s)
  }

  it("child <-- compiles: EventStream.fromFuture(future)") {
    val f: Future[Div] = Future.successful(div())
    div(child <-- EventStream.fromFuture(f))
  }

  it("child <-- compiles: Observable[Div], typed") {
    val o: Observable[Div] = ev.map(_ => div())
    div(child <-- o)
  }

  it("child <-- compiles: EventStream.fromValue(div())") {
    div(child <-- EventStream.fromValue(div()))
  }

  it("child <-- compiles: Var[Comp].signal") {
    val v = Var(Comp(div()))
    div(child <-- v.signal)
  }

  it("child <-- compiles: signal.map(comp), typed signal of Int") {
    val s: Signal[Int] = ev.toSignal(0)
    div(child <-- s.map(i => Comp(div(i))))
  }

  it("child <-- does not compile") {
    // Object
    assertTypeError("div(child <-- ev.map(_ => new Object()))")
    // List[Div], inline
    assertTypeError("div(child <-- ev.map(_ => List(div())))")
    // Option[Div], inline
    assertTypeError("div(child <-- ev.map(_ => Option(div())))")
  }

  it("child.maybe <-- compiles: Option[Div], inline Some / None") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Some(div())
        } else {
          None
        }
      }
    )
  }

  it("child.maybe <-- compiles: Option[Div], typed source") {
    val s: EventStream[Option[Div]] = ev.map(_ => Some(div()))
    div(child.maybe <-- s)
  }

  it("child.maybe <-- compiles: Option[Comp], inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Some(Comp(div()))
        } else {
          None
        }
      }
    )
  }

  it("child.maybe <-- compiles: Option[Comp], typed source") {
    val s: EventStream[Option[Comp]] = ev.map(_ => Some(Comp(div())))
    div(child.maybe <-- s)
  }

  it("child.maybe <-- compiles: Option[String], inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Some("text")
        } else {
          None
        }
      }
    )
  }

  it("child.maybe <-- compiles: Mixed Some(div()) / Some(\"text\"), inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Some(div())
        } else {
          Some("text")
        }
      }
    )
  }

  it("child.maybe <-- compiles: Some(Foo), user conversion, inline") {
    div(child.maybe <-- ev.map(i => Some(new Foo(s"foo-$i"))))
  }

  it("child.maybe <-- compiles: None / Some(Foo), inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Some(new Foo("foo"))
        } else {
          None
        }
      }
    )
  }

  it("child.maybe <-- compiles: EventStream.empty") {
    div(child.maybe <-- EventStream.empty)
  }

  it("child.maybe <-- compiles: Val(Some(div()))") {
    div(child.maybe <-- Val(Some(div())))
  }

  it("child.maybe <-- compiles: Val(None)") {
    div(child.maybe <-- Val(None))
  }

  it("child.maybe <-- compiles: Option.when(...)(div()), inline") {
    div(child.maybe <-- ev.map(i => Option.when(i > 0)(div())))
  }

  it("child.maybe <-- compiles: js.UndefOr[Div], inline js.defined / js.undefined") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined(div())
        } else {
          js.undefined
        }
      }
    )
  }

  it("child.maybe <-- compiles: js.UndefOr[Comp], inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined(Comp(div()))
        } else {
          js.undefined
        }
      }
    )
  }

  it("child.maybe <-- compiles: js.UndefOr[Div], typed source") {
    val s: EventStream[js.UndefOr[Div]] = ev.map(_ => js.defined(div()))
    div(child.maybe <-- s)
  }

  it("child.maybe <-- compiles: js.UndefOr[Div], .map[js.UndefOr[Div]] annotated") {
    div(
      child.maybe <-- ev.map[js.UndefOr[Div]](i => if (i > 0) js.defined(div()) else js.undefined)
    )
  }

  it("child.maybe <-- compiles: Val(js.defined(div()))") {
    div(child.maybe <-- Val(js.defined(div())))
  }

  it("child.maybe <-- compiles: js.UndefOr[Foo], user conversion, inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined(new Foo("foo"))
        } else {
          js.undefined
        }
      }
    )
  }

  it("child.maybe <-- compiles: Mixed js.defined(div()) / js.defined(\"text\"), inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined(div())
        } else {
          js.defined("text")
        }
      }
    )
  }

  it("child.maybe <-- compiles: Custom Maybe[Div], inline Just / Empty") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Just(div())
        } else {
          Empty
        }
      }
    )
  }

  it("child.maybe <-- compiles: Custom Maybe[Div], inline Just only") {
    div(child.maybe <-- ev.map(_ => Just(div())))
  }

  it("child.maybe <-- compiles: Custom Maybe[Div], typed source") {
    val s: EventStream[Maybe[Div]] = ev.map(_ => Just(div()))
    div(child.maybe <-- s)
  }

  it("child.maybe <-- compiles: Signal.fromFuture(future)") {
    val f: Future[Div] = Future.successful(div())
    div(child.maybe <-- Signal.fromFuture(f))
  }

  it("child.maybe <-- compiles: Signal.fromJsPromise(promise)") {
    val p: js.Promise[Div] = js.Promise.resolve[Div](div())
    div(child.maybe <-- Signal.fromJsPromise(p))
  }

  it("child.maybe <-- compiles: stream.toWeakSignal") {
    div(child.maybe <-- ev.map(_ => div()).toWeakSignal)
  }

  it("child.maybe <-- compiles: Var[Option[Div]].signal") {
    val v = Var[Option[Div]](None)
    div(child.maybe <-- v.signal)
  }

  it("child.maybe <-- compiles: Some(TextNode), inline") {
    div(child.maybe <-- ev.map(_ => Some(new TextNode("a"))))
  }

  it("child.maybe <-- compiles: js.defined(TextNode), inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined(new TextNode("a"))
        } else {
          js.undefined
        }
      }
    )
  }

  it("child.maybe <-- compiles: Just(TextNode), inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Just(new TextNode("a"))
        } else {
          Empty
        }
      }
    )
  }

  it("child.maybe <-- compiles: Signal[Option[Int]].map(_.map(toComp))") {
    val s: Signal[Option[Int]] = ev.toSignal(0).map(Some(_))
    div(child.maybe <-- s.map(_.map(i => Comp(div(i)))))
  }

  it("child.maybe <-- compiles: Signal[Option[Int]].map(_.map(toDiv))") {
    val s: Signal[Option[Int]] = ev.toSignal(0).map(Some(_))
    div(child.maybe <-- s.map(_.map(i => div(i))))
  }

  it("child.maybe <-- compiles: Signal[List[Div]].map(_.headOption)") {
    val s: Signal[List[Div]] = ev.toSignal(0).map(_ => List(div()))
    div(child.maybe <-- s.map(_.headOption))
  }

  it("child.maybe <-- compiles: Var[Option[Comp]].signal") {
    val v = Var[Option[Comp]](None)
    div(child.maybe <-- v.signal)
  }

  it("child.maybe <-- compiles: Observable[Option[Div]], typed") {
    val o: Observable[Option[Div]] = ev.map(_ => None)
    div(child.maybe <-- o)
  }

  it("child.maybe <-- compiles: EventStream.fromValue(Some(div()))") {
    div(child.maybe <-- EventStream.fromValue(Some(div())))
  }

  it("child.maybe <-- compiles: Val(Option.empty[Div])") {
    div(child.maybe <-- Val(Option.empty[Div]))
  }

  it("child.maybe <-- compiles: Signal[js.UndefOr[Int]].map(_.map(toComp))") {
    val s: Signal[js.UndefOr[Int]] = ev.toSignal(0).map(js.defined(_))
    div(child.maybe <-- s.map(_.map(i => Comp(div(i)))))
  }

  it("child.maybe <-- compiles: split, then headOption") {
    val s = ev.toSignal(0).map(List(_)).splitSeq(identity)(_ => div())
    div(child.maybe <-- s.map(_.headOption))
  }

  it("child.maybe <-- compiles: EventStream.fromValue(js.defined(div()))") {
    div(child.maybe <-- EventStream.fromValue(js.defined(div())))
  }

  it("child.maybe <-- compiles: EventStream.fromValue(Just(div()))") {
    div(child.maybe <-- EventStream.fromValue(Just(div())))
  }

  it("child.maybe <-- compiles: Custom Just(Comp) / Empty, inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Just(Comp(div()))
        } else {
          Empty
        }
      }
    )
  }

  it("child.maybe <-- compiles: Custom Just(\"text\") / Empty, inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Just("text")
        } else {
          Empty
        }
      }
    )
  }

  it("child.maybe <-- compiles: Custom Just(Foo), user conversion, inline") {
    div(
      child.maybe <-- ev.map { i =>
        if (i > 0) {
          Just(new Foo("foo"))
        } else {
          Empty
        }
      }
    )
  }

  it("child.maybe <-- compiles: Val(Just(div()))") {
    div(child.maybe <-- Val(Just(div())))
  }

  it("child.maybe <-- does not compile") {
    // Option[Object]
    assertTypeError("div(child.maybe <-- ev.map(_ => Option(new Object())))")
    // List[Div]
    assertTypeError("div(child.maybe <-- ev.map(_ => List(div())))")
  }

  it("text <-- compiles: String, inline") {
    div(text <-- ev.map(i => s"text-$i"))
  }

  it("text <-- compiles: String, typed source") {
    val s: EventStream[String] = ev.map(i => s"text-$i")
    div(text <-- s)
  }

  it("text <-- compiles: Int, inline") {
    div(text <-- ev.map(i => i))
  }

  it("text <-- compiles: Int, typed source") {
    val s: EventStream[Int] = ev.map(i => i)
    div(text <-- s)
  }

  it("text <-- compiles: Custom RenderableText type, inline") {
    div(text <-- ev.map(i => Celsius(i.toDouble)))
  }

  it("text <-- compiles: EventStream.empty") {
    div(text <-- EventStream.empty)
  }

  it("text <-- compiles: TextNode, typed source") {
    val s: EventStream[TextNode] = ev.map(_ => new TextNode("a"))
    div(text <-- s)
  }

  it("text <-- does not compile") {
    // Div
    assertTypeError("div(text <-- ev.map(_ => div()))")
    // Option[String]
    assertTypeError("div(text <-- ev.map(_ => Option(\"a\")))")
  }

  it("text.maybe <-- compiles: Option[String], inline") {
    div(
      text.maybe <-- ev.map { i =>
        if (i > 0) {
          Some("a")
        } else {
          None
        }
      }
    )
  }

  it("text.maybe <-- compiles: Option[Int], typed source") {
    val s: EventStream[Option[Int]] = ev.map(i => Some(i))
    div(text.maybe <-- s)
  }

  it("text.maybe <-- compiles: Option[Celsius], inline") {
    div(text.maybe <-- ev.map(i => Some(Celsius(i.toDouble))))
  }

  it("text.maybe <-- compiles: js.UndefOr[String], inline") {
    div(
      text.maybe <-- ev.map { i =>
        if (i > 0) {
          js.defined("a")
        } else {
          js.undefined
        }
      }
    )
  }

  it("text.maybe <-- compiles: js.UndefOr[String], typed source") {
    val s: EventStream[js.UndefOr[String]] = ev.map(_ => js.defined("a"))
    div(text.maybe <-- s)
  }

  it("text.maybe <-- compiles: Val(js.defined(\"a\"))") {
    div(text.maybe <-- Val(js.defined("a")))
  }

  it("text.maybe <-- compiles: Custom Maybe[String], inline Just / Empty") {
    div(
      text.maybe <-- ev.map { i =>
        if (i > 0) {
          Just("a")
        } else {
          Empty
        }
      }
    )
  }

  it("text.maybe <-- compiles: Custom Maybe[String], typed source") {
    val s: EventStream[Maybe[String]] = ev.map(_ => Just("a"))
    div(text.maybe <-- s)
  }

  it("text.maybe <-- compiles: Val(None)") {
    div(text.maybe <-- Val(None))
  }

  it("text.maybe <-- compiles: EventStream.empty") {
    div(text.maybe <-- EventStream.empty)
  }

  it("text.maybe <-- compiles: Signal[Option[Int]].map(_.map(_.toString))") {
    val s: Signal[Option[Int]] = ev.toSignal(0).map(Some(_))
    div(text.maybe <-- s.map(_.map(_.toString)))
  }

  it("text.maybe <-- compiles: Var[Option[String]].signal") {
    val v = Var[Option[String]](None)
    div(text.maybe <-- v.signal)
  }

  it("text.maybe <-- compiles: Observable[Option[Int]], typed") {
    val o: Observable[Option[Int]] = ev.map(Some(_))
    div(text.maybe <-- o)
  }

  it("text.maybe <-- does not compile") {
    // plain String, inline
    assertTypeError("div(text.maybe <-- ev.map(_ => \"a\"))")
    // Option[Div]
    assertTypeError("div(text.maybe <-- ev.map(_ => Option(div())))")
  }

  it("children <-- compiles: List[Div], inline") {
    div(children <-- ev.map(_ => List(div())))
  }

  it("children <-- compiles: Seq[Comp], typed source") {
    val s: EventStream[Seq[Comp]] = ev.map(_ => Seq(Comp(div())))
    div(children <-- s)
  }

  it("children <-- compiles: js.Array[Div], typed source") {
    val s: EventStream[js.Array[Div]] = ev.map(_ => js.Array(div()))
    div(children <-- s)
  }

  it("children <-- compiles: split result") {
    val s = ev.toSignal(0).map(List(_)).splitSeq(identity)(_ => div())
    div(children <-- s)
  }

  it("children <-- compiles: Signal[List[Int]].map(_.map(toComp))") {
    val s: Signal[List[Int]] = ev.toSignal(0).map(List(_))
    div(children <-- s.map(_.map(i => Comp(div(i)))))
  }

  it("children <-- does not compile") {
    // Option[Div]
    assertTypeError("div(children <-- ev.map(_ => Option(div())))")
  }

  // -- MaybeChild conversions only apply in child.maybe <-- --

  it("js.UndefOr's own methods are unaffected by child.maybe conversions") {
    // These would be ambiguous (a compile error) if the conversions applied to method calls.
    val el = div(idAttr := "a")
    val maybeDiv: js.UndefOr[Div] = el
    val kept: js.UndefOr[Div] = maybeDiv.filter(_.ref.id == "a")
    val dropped: js.UndefOr[Div] = maybeDiv.filter(_.ref.id == "b")
    val maybeId: js.UndefOr[String] = maybeDiv.map(_.ref.id)
    val isDefined: Boolean = maybeDiv.nonEmpty
    // #Note: on Scala 3, ScalaTest's `assert(undefOr.nonEmpty)` crashes the Scala.js
    //  backend, so these assertions go through `.toOption` / vals.
    assert(kept.toOption.contains(el))
    assert(dropped.toOption.isEmpty)
    assert(maybeId.toOption.contains("a"))
    assert(isDefined)
  }

  it("child.maybe conversions don't apply to method calls") {
    assertTypeError("js.defined(div()).maybeNode")
    assertTypeError("Some(div()).maybeNode")
    assertTypeError("Just(div()).maybeNode")
    assertTypeError("Just(div()).filter(_ => true)")
    assertTypeError("Just(div()).get")
  }

  it("child.maybe conversions don't apply to other expected types") {
    assertTypeError("val x: Option[Node] = Just(div())")
    assertTypeError("val x: Option[Node] = js.defined(div())")
    assertTypeError("val x: js.UndefOr[Node] = Just(div())")
    assertTypeError("val x: js.UndefOr[Node] = Some(div())")
  }
}
