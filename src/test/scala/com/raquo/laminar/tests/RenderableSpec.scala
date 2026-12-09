package com.raquo.laminar.tests

import com.raquo.ew
import com.raquo.laminar.api.L._
import com.raquo.laminar.inserters.Inserter
import com.raquo.laminar.modifiers.{RenderableInserter, RenderableNode, RenderableText}
import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.utils.UnitSpec

import scala.collection.mutable
import scala.scalajs.js

// #TODO: The assertions of subscription counts are not specific enough due to changes to node ownership hierarchy. We'll try to bring that back. WIP.
class RenderableSpec extends UnitSpec {

  object TextNodeImplicits extends BaseTrait {
    implicit val intRenderableX: RenderableText[Int] = RenderableText("%04d".format(_))
  }

  trait BaseTrait {
    implicit val boolRenderable: RenderableText[Boolean] = RenderableText(_.toString.toUpperCase())
  }

  it("Custom RenderableText implicits") {

    import TextNodeImplicits._

    val el = div(
      1,
      true,
      2.0,
      text <-- Val(3),
      text <-- Val(4.0),
      text <-- Val(false)
    )

    mount(el)

    expectNode(
      div of (
        "0001", // Int – using custom implicit val
        "TRUE", // Boolean – using custom implicit val
        "2", // Double – using built-in implicit val
        sentinel,
        "0003", // Int – using custom implicit val
        sentinel,
        "4", // Double – using built-in implicit val
        sentinel,
        "FALSE" // Boolean – using custom implicit val
      )
    )
  }

  trait Component {
    val node: ReactiveElement.Base
  }

  trait InputComponent extends Component {
    override val node: Input
  }

  class TextInputComponent(mods: Modifier[Input]*) extends InputComponent {
    override val node: Input = input(
      cls("Input"),
      typ("text"),
      mods
    )
  }

  implicit val componentRenderable: RenderableNode[Component] = RenderableNode(_.node)

  /** A component type that can only be rendered as a `children <--` list item, not as
    * a single `child <--` node. It has a [[RenderableInserter]] instance below, but
    * deliberately NO [[RenderableNode]] instance. `InserterComponent` is not itself an
    * [[Inserter]] either, so it does not get the built-in `inserterRenderable`.
    */
  trait InserterComponent {
    val inserter: Inserter
  }

  implicit val inserterComponentRenderable: RenderableInserter[InserterComponent] =
    new RenderableInserter[InserterComponent] {
      override def asInserter(value: InserterComponent): Inserter = value.inserter
    }

  val sampleInserterComponent: InserterComponent = new InserterComponent {
    override val inserter: Inserter = span("sample")
  }

  it("Component rendering") {

    def component(id: String) = new TextInputComponent(idAttr(id))

    def componentOption(idSuffix: String = "") = Option(component("Option" + idSuffix))

    def componentsList(idSuffix: String = "") = List(component("List" + idSuffix))

    def componentsVector(idSuffix: String = "") = Vector(component("Vector" + idSuffix))

    def componentsBuffer(idSuffix: String = "") = mutable.Buffer(component("Buffer" + idSuffix))

    def componentsScalaArray(idSuffix: String = "") = scala.Array(component("ScalaArray" + idSuffix))

    def componentsJsArray(idSuffix: String = "") = ew.JsArray(component("JsArray" + idSuffix))

    def componentsSjsArray(idSuffix: String = "") = js.Array(component("SjsArray" + idSuffix))

    object forElement {

      val componentSignal = Val(component("Solo.child"))

      val componentOptionSignal = Val(componentOption(".child.maybe"))

      val componentListSignal = Val(componentsList(".children"))

      val componentVectorSignal = Val(componentsVector(".children"))
    }

    object forInsert {

      val componentSignal = Val(component("Solo.child.onMountInsert"))

      val componentOptionSignal = Val(componentOption(".child.maybe.onMountInsert"))

      val componentListSignal = Val(componentsList(".children.onMountInsert"))

      val componentVectorSignal = Val(componentsVector(".children.onMountInsert"))
    }

    // --

    val el1 = div(
      component("Solo"),
      componentOption(),
      componentsList(),
      componentsVector(),
      componentsBuffer(),
      componentsScalaArray(),
      componentsJsArray(),
      componentsSjsArray()
    )

    mount(el1, "Static values")

    expectNode(
      div of (
        input of (idAttr is "Solo"),
        input of (idAttr is "Option"),
        input of (idAttr is "List"),
        input of (idAttr is "Vector"),
        input of (idAttr is "Buffer"),
        input of (idAttr is "ScalaArray"),
        input of (idAttr is "JsArray"),
        input of (idAttr is "SjsArray")
      )
    )

    // Ensure that we don't accidentally use dynamic inserters
    // We expect 8 subscriptions - one pilot sub for each of child elements.
    // Dynamic inserters would add their sentinels' subscriptions.
    assertEquals(ReactiveElement.numDynamicSubscriptions(el1, includeInserters = true), 8)

    unmount()

    // --

    val el2 = div(
      child <-- forElement.componentSignal,
      child.maybe <-- forElement.componentOptionSignal,
      children <-- forElement.componentListSignal,
      children <-- forElement.componentVectorSignal
    )

    mount(el2, "Dynamic children")

    expectNode(
      div of (
        sentinel,
        input of (idAttr is "Solo.child"),
        sentinel,
        input of (idAttr is "Option.child.maybe"),
        sentinel,
        input of (idAttr is "List.children"),
        sentinel,
        sentinel,
        input of (idAttr is "Vector.children"),
        sentinel
      )
    )

    // Expect 3 subscriptions per child:
    // - the inserter's sentinel's pilot sub, and in that sentinel:
    //   - the inserter's own subscription
    //   - the child element's pilot sub
    assertEquals(ReactiveElement.numDynamicSubscriptions(el2, includeInserters = true), 12)

    unmount()

    // --

    val el3 = div(
      onMountInsert(_ => component("Solo.onMountInsert")),
      onMountInsert(_ => child <-- forInsert.componentSignal),
      onMountInsert(_ => child.maybe <-- forInsert.componentOptionSignal),
      onMountInsert(_ => children <-- forInsert.componentListSignal),
      onMountInsert(_ => children <-- forInsert.componentVectorSignal)
    )

    mount(el3)

    expectNode(
      div of (
        sentinel,
        input of (idAttr is "Solo.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "Solo.child.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "Option.child.maybe.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "List.children.onMountInsert"),
        sentinel,
        sentinel,
        sentinel,
        input of (idAttr is "Vector.children.onMountInsert"),
        sentinel
      )
    )

    // Expect 3 subscriptions for the static child:
    // - onMountInsert's sentinel's pilot sub, and in that sentinel:
    //   - onMountInsert itself
    //   - the child element's pilot sub
    // And 5 subscriptions per dynamic inserter's child:
    // - onMountInsert's sentinel's pilot sub, and in that sentinel:
    //   - onMountInsert itself
    //   - the dynamic inserter's sentinel's pilot sub, and in that sentinel:
    //     - the dynamic inserter's own subscription
    //     - the child element's pilot sub
    assertEquals(ReactiveElement.numDynamicSubscriptions(el3, includeInserters = true), 23)
  }

  it("Component with only a RenderableNode instance satisfies RenderableInserter") {

    // Note: Component does not have a RenderableInserter instance.

    // Compile-level: get the right instance
    val renderableInserter = implicitly[RenderableInserter[Component]]
    assert(renderableInserter eq componentRenderable)

    // Runtime: the Component flows through `children <--`, which requires RenderableInserter.
    val bus = new EventBus[List[Component]]

    val el = div(
      "before",
      children <-- bus.events,
      "after"
    )

    mount(el)

    // Before the first emission only the leading (reserved-spot) sentinel exists;
    // `children <--` creates its trailing sentinel lazily on the first update.
    expectNode(
      div of (
        "before",
        sentinel,
        "after"
      )
    )

    bus.emit(List(
      new TextInputComponent(idAttr("a")),
      new TextInputComponent(idAttr("b"))
    ))

    expectNode(
      div of (
        "before",
        sentinel,
        input of (idAttr is "a"),
        input of (idAttr is "b"),
        sentinel,
        "after"
      )
    )
  }

  it("Component with only a RenderableInserter instance works in children <-- but not child <--") {

    // Note: InserterComponent has a RenderableInserter instance, but NO RenderableNode.

    // Compile-level: RenderableInserter resolves (and is exactly our instance)...
    val renderableInserter = implicitly[RenderableInserter[InserterComponent]]
    assert(renderableInserter eq inserterComponentRenderable)

    // ...but there is no RenderableNode instance for it.
    assertTypeError("implicitly[RenderableNode[InserterComponent]]")

    // Therefore `child <--` (which requires RenderableNode) does NOT compile,
    // while `children <--` (which requires RenderableInserter) does.
    assertTypeError("child <-- Val(sampleInserterComponent)")
    assertCompiles("children <-- Val(List(sampleInserterComponent))")

    // Runtime: the Component flows through `children <--`, which requires RenderableInserter.
    val bus = new EventBus[List[InserterComponent]]

    val el = div(
      "before",
      children <-- bus.events,
      "after"
    )

    mount(el)

    // Before the first emission only the leading (reserved-spot) sentinel exists;
    // `children <--` creates its trailing sentinel lazily on the first update.
    expectNode(
      div of (
        "before",
        sentinel,
        "after"
      )
    )

    def component(id: String): InserterComponent = new InserterComponent {
      override val inserter: Inserter = input(idAttr(id))
    }

    bus.emit(List(component("a"), component("b")))

    expectNode(
      div of (
        "before",
        sentinel,
        input of (idAttr is "a"),
        input of (idAttr is "b"),
        sentinel,
        "after"
      )
    )
  }

  it("Regular node rendering") {

    def node(id: String) = input(idAttr(id))

    def nodeOption(idSuffix: String = "") = Option(node("Option" + idSuffix))

    def nodeList(idSuffix: String = "") = List(node("List" + idSuffix))

    def nodeVector(idSuffix: String = "") = Vector(node("Vector" + idSuffix))

    def nodeBuffer(idSuffix: String = "") = mutable.Buffer(node("Buffer" + idSuffix))

    def nodeScalaArray(idSuffix: String = "") = scala.Array(node("ScalaArray" + idSuffix))

    def nodeJsArray(idSuffix: String = "") = ew.JsArray(node("JsArray" + idSuffix))

    def nodeSjsArray(idSuffix: String = "") = js.Array(node("SjsArray" + idSuffix))

    object forElement {

      val nodeSignal = Val(node("Solo.child"))

      val nodeOptionSignal = Val(nodeOption(".child.maybe"))

      val nodeListSignal = Val(nodeList(".children"))

      val nodeVectorSignal = Val(nodeVector(".children"))
    }

    object forInsert {

      val nodeSignal = Val(node("Solo.child.onMountInsert"))

      val nodeOptionSignal = Val(nodeOption(".child.maybe.onMountInsert"))

      val nodeListSignal = Val(nodeList(".children.onMountInsert"))

      val nodeVectorSignal = Val(nodeVector(".children.onMountInsert"))
    }

    // --

    val el1 = div(
      node("Solo"),
      nodeOption(),
      nodeList(),
      nodeVector(),
      nodeBuffer(),
      nodeScalaArray(),
      nodeJsArray(),
      nodeSjsArray()
    )

    mount(el1, "Static values")

    expectNode(
      div of (
        input of (idAttr is "Solo"),
        input of (idAttr is "Option"),
        input of (idAttr is "List"),
        input of (idAttr is "Vector"),
        input of (idAttr is "Buffer"),
        input of (idAttr is "ScalaArray"),
        input of (idAttr is "JsArray"),
        input of (idAttr is "SjsArray")
      )
    )

    // Ensure that we don't accidentally use dynamic inserters
    // We expect 8 subscriptions - one pilot sub for each of child elements.
    // Dynamic inserters would add their sentinels' subscriptions.
    assertEquals(ReactiveElement.numDynamicSubscriptions(el1, includeInserters = true), 8)

    unmount()

    // --

    val el2 = div(
      child <-- forElement.nodeSignal,
      child.maybe <-- forElement.nodeOptionSignal,
      children <-- forElement.nodeListSignal,
      children <-- forElement.nodeVectorSignal
    )

    mount(el2, "Dynamic children")

    expectNode(
      div of (
        sentinel,
        input of (idAttr is "Solo.child"),
        sentinel,
        input of (idAttr is "Option.child.maybe"),
        sentinel,
        input of (idAttr is "List.children"),
        sentinel,
        sentinel,
        input of (idAttr is "Vector.children"),
        sentinel
      )
    )

    // Expect 3 subscriptions per child:
    // - the inserter's sentinel's pilot sub, and in that sentinel:
    //   - the inserter's own subscription
    //   - the child element's pilot sub
    assertEquals(ReactiveElement.numDynamicSubscriptions(el2, includeInserters = true), 12)

    unmount()

    // --

    val el3 = div(
      onMountInsert(_ => node("Solo.onMountInsert")),
      onMountInsert(_ => child <-- forInsert.nodeSignal),
      onMountInsert(_ => child.maybe <-- forInsert.nodeOptionSignal),
      onMountInsert(_ => children <-- forInsert.nodeListSignal),
      onMountInsert(_ => children <-- forInsert.nodeVectorSignal)
    )

    mount(el3)

    expectNode(
      div of (
        sentinel,
        input of (idAttr is "Solo.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "Solo.child.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "Option.child.maybe.onMountInsert"),
        sentinel,
        sentinel,
        input of (idAttr is "List.children.onMountInsert"),
        sentinel,
        sentinel,
        sentinel,
        input of (idAttr is "Vector.children.onMountInsert"),
        sentinel
      )
    )

    // Expect 3 subscriptions for the static child:
    // - onMountInsert's sentinel's pilot sub, and in that sentinel:
    //   - onMountInsert itself
    //   - the child element's pilot sub
    // And 5 subscriptions per dynamic inserter's child:
    // - onMountInsert's sentinel's pilot sub, and in that sentinel:
    //   - onMountInsert itself
    //   - the dynamic inserter's sentinel's pilot sub, and in that sentinel:
    //     - the dynamic inserter's own subscription
    //     - the child element's pilot sub
    assertEquals(ReactiveElement.numDynamicSubscriptions(el3, includeInserters = true), 23)
  }

  it("RenderableText with child and text <--") {

    val bus = new EventBus[Int]

    val el = div(
      child <-- bus.events.map {
        case 0 => "empty-0"
        case _ => div("div-0")
      },
      child <-- bus.events.map {
        case 0 => 1
        case _ => div("div-1")
      },
      child <-- bus.events.map {
        case 0 => 2
        case _ => "text-2"
      },
      child <-- bus.events.map {
        case 0 => new TextInputComponent()
        case _ => "text-3"
      },
      child <-- bus.events.mapTo(new TextNode("4")),
      text <-- bus.events.mapTo(new TextNode("5")),
      child <-- bus.events.map {
        case 0 => 6
        case _ => "text-6"
      },
      // #TODO[Scala] I should not need `TextNode` type param here,
      //  but I can't figure out how to make implicits work.
      text <-- bus.events.map[TextNode] {
        case 0 => 7
        case _ => "text-7"
      }
    )

    mount(el)

    bus.emit(0)

    expectNode(
      div of (
        sentinel,
        "empty-0",
        sentinel,
        "1",
        sentinel,
        "2",
        sentinel,
        input,
        sentinel,
        "4",
        sentinel,
        "5",
        sentinel,
        "6",
        sentinel,
        "7"
      )
    )

    bus.emit(1)

    expectNode(
      div of (
        sentinel,
        div of ("div-0"),
        sentinel,
        div of ("div-1"),
        sentinel,
        "text-2",
        sentinel,
        "text-3",
        sentinel,
        "4",
        sentinel,
        "5",
        sentinel,
        "text-6",
        sentinel,
        "text-7"
      )
    )
  }

  it("child <-- and child.maybe <-- apply the user's implicit conversions to elements") {
    import scala.language.implicitConversions

    class Foo(val label: String)

    implicit def fooToDiv(foo: Foo): Div = div(foo.label)

    val bus = new EventBus[Int]

    val el = div(
      child <-- bus.events.map(i => new Foo(s"foo-$i")),
      child <-- bus.events.map {
        case 0 => new Foo("mixed-foo")
        case _ => "mixed-text"
      },
      child.maybe <-- bus.events.map(i => Some(new Foo(s"some-foo-$i"))),
      child.maybe <-- bus.events.map {
        case 0 => None
        case _ => Some(new Foo("maybe-foo"))
      },
      child.maybe <-- bus.events.map {
        case 0 => js.undefined
        case _ => js.defined(new Foo("undef-or-foo"))
      }
    )

    mount(el)

    withClue("Emit 0:") {
      bus.emit(0)

      expectNode(
        div of (
          sentinel,
          div of "foo-0",
          sentinel,
          div of "mixed-foo",
          sentinel,
          div of "some-foo-0",
          sentinel,
          sentinel, // None
          sentinel,
          sentinel // js.undefined
        )
      )
    }

    withClue("Emit 1:") {
      bus.emit(1)

      expectNode(
        div of (
          sentinel,
          div of "foo-1",
          sentinel,
          "mixed-text",
          sentinel,
          div of "some-foo-1",
          sentinel,
          div of "maybe-foo",
          sentinel,
          div of "undef-or-foo"
        )
      )
    }
  }

  it("child <-- and child.maybe <-- do not accept values without RenderableNode") {
    assertTypeError("div(child <-- Val(new Object()))")
    // Typed sources of text-like values need `text <--`
    assertTypeError("val s: EventStream[String] = EventStream.empty; div(child <-- s)")
    assertTypeError("val s: EventStream[Int] = EventStream.empty; div(child <-- s)")
    assertTypeError("div(child <-- Val(List(span())))")
    assertTypeError("div(child.maybe <-- Val(Option(new Object())))")
  }

  it("RenderableText with child.maybe") {

    val bus = new EventBus[Int]

    val el = div(
      child.maybe <-- bus.events.map {
        case 0 => None
        case _ => Some(div("div-0"))
      },
      child.maybe <-- bus.events.map {
        case 0 => None
        case _ => Some(1)
      },
      child.maybe <-- bus.events.map {
        case 0 => Some(2)
        case _ => Some("text-2")
      },
      child.maybe <-- bus.events.map {
        case 0 => Some(new TextInputComponent())
        case _ => Some("text-3")
      },
      child.maybe <-- bus.events.mapTo(Some(new TextNode("4")))
    )

    mount(el)

    bus.emit(0)

    expectNode(
      div of (
        sentinel,
        sentinel,
        sentinel,
        sentinel,
        sentinel,
        "2",
        sentinel,
        input,
        sentinel,
        "4"
      )
    )

    bus.emit(1)

    expectNode(
      div of (
        sentinel,
        div of ("div-0"),
        sentinel,
        "1",
        sentinel,
        "text-2",
        sentinel,
        "text-3",
        sentinel,
        "4"
      )
    )
  }

  it("RenderableText with static children") {

    val el = div(
      false,
      "string-0",
      1,
      2.0,
      if (true) "string-3" else 3,
      if (true) 4 else "string-4",
    )

    mount(el)

    expectNode(
      div of (
        "false",
        "string-0",
        "1",
        "2",
        "string-3",
        "4"
      )
    )
  }
}
