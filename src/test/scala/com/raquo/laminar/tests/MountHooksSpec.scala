package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.AirstreamFixtures.Effect
import com.raquo.laminar.fixtures.TestableOwner
import com.raquo.laminar.inserters.CollectionCommand
import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.utils.UnitSpec

import scala.collection.mutable

// #TODO: The assertions of subscription counts are not specific enough due to changes to node ownership hierarchy. We'll try to bring that back. WIP.
class MountHooksSpec extends UnitSpec {

  it("onMountCallback infers precise type and provides implicit owner") {

    var value = 0

    val bus = new EventBus[Int]
    val observer = Observer[Int](ev => value = ev)

    val el = div(
      "Hello",
      onMountCallback(ctx => {
        import ctx.owner
        val x: Div = ctx.thisNode
        bus.events.addObserver(observer) // using owner implicitly
      })
    )

    // --

    bus.writer.onNext(1)

    assert(value == 0) // not subscribed yet

    mount(el)

    bus.writer.onNext(2)

    assert(value == 2)
  }

  it("onMountBind works and infers precise type") {

    var value = 0
    var numMountCalls = 0

    val bus = new EventBus[Int]
    val observer = Observer[Int](ev => value = ev)

    val el = div(
      "Hello",
      onMountBind(ctx => {
        val x: Div = ctx.thisNode
        numMountCalls += 1
        bus.events --> observer
      })
    )

    // --

    bus.writer.onNext(1)

    assert(value == 0) // not subscribed yet
    assert(numMountCalls == 0)

    // --

    mount(el)

    assert(value == 0)
    assert(numMountCalls == 1)

    numMountCalls = 0

    // --

    bus.writer.onNext(2)

    assert(value == 2)
    assert(numMountCalls == 0)

    // --

    unmount()

    assert(value == 2)
    assert(numMountCalls == 0)

    // --

    bus.writer.onNext(3) // unmounted

    assert(value == 2)
    assert(numMountCalls == 0)

    // --

    mount(el)

    assert(value == 2)
    assert(numMountCalls == 1)

    numMountCalls = 0

    // --

    bus.writer.onNext(4)

    assert(value == 4)

    assert(numMountCalls == 0)
  }

  it("onMountCallback and onUnmountCallback work for repeated mounting") {

    var numMounts = 0
    var numUnmounts = 0

    val el = div(
      "Hello",
      onMountCallback(_ => numMounts += 1),
      onUnmountCallback(_ => numUnmounts += 1)
    )

    assert(numMounts == 0)
    assert(numUnmounts == 0)

    // --

    mount(el)

    assert(numMounts == 1)
    assert(numUnmounts == 0)

    numMounts = 0

    // --

    unmount()

    assert(numMounts == 0)
    assert(numUnmounts == 1)

    numUnmounts = 0

    // --

    mount(el)

    assert(numMounts == 1)
    assert(numUnmounts == 0)

    numMounts = 0

    // --

    unmount()

    assert(numMounts == 0)
    assert(numUnmounts == 1)

    numUnmounts = 0
  }

  it("onMountInsert child") {

    val nameVar = Var[String]("Nikita")
    var numMountCalls = 0

    val signal = nameVar.signal
    val stream = signal.updates

    val el = div(
      "Hello ",
      onMountInsert { c =>
        numMountCalls += 1
        child <-- signal.map(name => span(name))
      },
      onMountInsert { c =>
        child <-- stream.map(name => div(name))
      },
      " world"
    )

    withClue("before first mount:") {
      expectNode(el.ref, div.of("Hello ", sentinel, sentinel, " world"))

      assert(numMountCalls == 0) // important part of API. We reserve the spot but don't call the hook yet.
    }

    withClue("first mount:") {

      mount(el)

      expectNode(div.of("Hello ", sentinel, sentinel, span.of("Nikita"), sentinel, sentinel, " world"))
      assert(numMountCalls == 1)

      numMountCalls = 0
    }

    withClue("first mounted event:") {
      nameVar.writer.onNext("Yan")

      expectNode(div.of("Hello ", sentinel, sentinel, span.of("Yan"), sentinel, sentinel, div.of("Yan"), " world"))
      assert(numMountCalls == 0)
    }

    withClue("first unmounted event:") {

      unmount()

      nameVar.writer.onNext("Igor") // Var updates, but element won't be populated until re-mounted

      expectNode(el.ref, div.of("Hello ", sentinel, sentinel, span.of("Yan"), sentinel, sentinel, div.of("Yan"), " world"), "unmounted")
      assert(numMountCalls == 0)
    }

    withClue("unmounted event with other obs:") {

      val owner = new TestableOwner
      signal.foreach(_ => ())(using owner)
      stream.foreach(_ => ())(using owner)
      nameVar.writer.onNext("Igor2") // this value will be resurrected when remounting, and DOM nodes will be fine
      owner.killSubscriptions()

      expectNode(el.ref, div.of("Hello ", sentinel, sentinel, span.of("Yan"), sentinel, sentinel, div.of("Yan"), " world"), "unmounted")
      assert(numMountCalls == 0)
      assert(signal.now() == "Igor2")
    }

    withClue("re-mount:") {

      mount(el)

      expectNode(div.of("Hello ", sentinel, sentinel, span.of("Igor2"), sentinel, sentinel, div.of("Yan"), " world"))
      assert(numMountCalls == 1)

      numMountCalls = 0
    }

    withClue("first event after re-mounting:") {
      nameVar.writer.onNext("Elan")

      expectNode(div.of("Hello ", sentinel, sentinel, span.of("Elan"), sentinel, sentinel, div.of("Elan"), " world"))
      assert(numMountCalls == 0)
    }
  }

  it("onMountBind cancels previous dynamic subscriptions on unmount") {

    val num = Var(1)

    var numModCalls = 0
    var numBindCalls = 0
    var numSignalCalls = 0

    val signal = num.signal.map(n => {
      numSignalCalls += 1
      "x" + n
    })

    val el = div(
      "Hello ",
      Modifier { _ => numModCalls += 1 },
      onMountBind { _ =>
        numBindCalls += 1
        title <-- signal
      },
      " world"
    )

    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)

    assert(numModCalls == 1)
    assert(numBindCalls == 10)
    assert(numSignalCalls == 1)

    // 2 subs:
    // - onMountBind,
    // - title <-- signal
    // Note that el's pilot sub is owned by el's parent, not el.
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 2
  }

  it("onMountInsert child cancels previous dynamic subscriptions on unmount") {

    val num = Var(1)

    var numModCalls = 0
    var numBindCalls = 0
    var numSignalCalls = 0

    val signal = num.signal.map(n => {
      numSignalCalls += 1
      span("x" + n)
    })

    val el = div(
      "Hello ",
      Modifier { _ => numModCalls += 1 },
      onMountInsert { _ =>
        numBindCalls += 1
        child <-- signal
      },
      " world"
    )

    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)

    assert(numModCalls == 1)
    assert(numBindCalls == 10)
    assert(numSignalCalls == 1)

    assert(el.ref.childNodes.length == 5) // Checks that onMountInsert properly discards of old items

    // 5 subs:
    // - onMountInsert's sentinel's pilot subscription, and in that sentinel:
    //   - onMountInsert itself
    //   - `child <-- signal`'s sentinel's pilot subscription, and in that sentinel:
    //     - the `child <-- signal` subscription itself
    //     - child's pilot subscription
    // Note: el's pilot sub is owned by el's parent, not el.
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5
  }

  it("onMountInsert children cancels previous dynamic subscriptions on unmount") {

    val num = Var(1)

    var numModCalls = 0
    var numBindCalls = 0
    var numSignalCalls = 0

    val signal = num.signal.map(n => {
      numSignalCalls += 1
      span("a" + n) :: span("b" + n) :: span("c" + n) :: Nil
    })

    val el = div(
      "Hello ",
      Modifier { _ => numModCalls += 1 },
      onMountInsert { _ =>
        numBindCalls += 1
        children <-- signal
      },
      " world"
    )

    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)
    unmount()
    mount(el)

    assert(numModCalls == 1)
    assert(numBindCalls == 10)
    assert(numSignalCalls == 1)


    // 7 subs:
    // - onMountInsert's sentinel's pilot subscription, and in that sentinel:
    //   - onMountInsert itself
    //   - `children <-- signal`'s sentinel's pilot subscription, and in that sentinel:
    //     - the `children <-- signal` subscription itself
    //     - 3x subs, for each child's pilot subscription
    // Note: el's pilot sub is owned by el's parent, not el.
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 7
  }

  it("onMountInsert switches between different types of inserters (signals)") {

    var numModCalls = 0
    var numBindCalls = 0
    var numChildrenSignalCalls = 0

    // --

    val xChildIx = Var(1)

    val xChildSignal = xChildIx.signal.map { n =>
      numChildrenSignalCalls += 1
      span("x" + n)
    }

    // --

    val yChildrenIx = Var(1)

    val yChildrenSignal = yChildrenIx.signal.map { n =>
      Range.inclusive(1, n).map(i => div(s"y$i/$n"))
    }

    // --

    val zChildrenIx = Var(1)

    val zChildrenSignal = zChildrenIx.signal.map { n =>
      Range.inclusive(1, n).map(i => p(s"z$i/$n"))
    }

    // --

    val xChildInserter = child <-- xChildSignal

    val yChildrenInserter = children <-- yChildrenSignal

    var dynamicInserter: Inserter = xChildInserter

    // --

    val el = div(
      "Hello ",
      Modifier { _ => numModCalls += 1 },
      onMountInsert { _ =>
        numBindCalls += 1
        dynamicInserter
      },
      children <-- zChildrenSignal,
      " world"
    )

    mount("onMountInsert child <--:", el)

    // The 6 fixed subs, SAME THROUGHOUT THIS TEST:
    // - onMountInsert's sentinel's pilot sub, and in that sentinel:
    //   - onMountInsert itself
    //   - dynamicInserter's sentinel's pilot sub, and in that sentinel:
    //     - the dynamicInserter subscription itself
    // - `children <-- zChildrenSignal`'s sentinel's pilot sub, and in that sentinel:
    //   - the `children <-- zChildrenSignal` subscription itself

    // 8 subs:
    // - 6 fixed subs (see above)
    // - plus one pilot sub per content element:
    //   - 1 from dynamicInserter
    //   - 1 from `children <-- zChildrenSignal`.
    //
    // Note: el's own pilotSubscription is owned by el's parent, not el itself
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 8

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x1",
        sentinel,
        p of "z1/1",
        sentinel,
        " world"
      )
    )

    // --

    xChildIx.set(2)

    zChildrenIx.set(2)

    // 6 fixed (see above) + 1 from dynamicInserter + 2 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 9

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x2",
        sentinel,
        p of "z1/2",
        p of "z2/2",
        sentinel,
        " world"
      )
    )

    // --

    unmount()

    xChildIx.set(3)

    zChildrenIx.set(3)

    mount("onMountInsert child <-- AGAIN:", el)

    // 6 fixed (see above) + 1 from dynamicInserter + 3 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 10

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x3",
        sentinel,
        p of "z1/3",
        p of "z2/3",
        p of "z3/3",
        sentinel,
        " world"
      )
    )

    // --

    unmount()

    dynamicInserter = yChildrenInserter

    mount("onMountInsert SWITCH to children <--:", el)

    // 6 fixed (see above) + 1 from dynamicInserter + 3 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 10

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/1",
        sentinel,
        sentinel,
        p of "z1/3",
        p of "z2/3",
        p of "z3/3",
        sentinel,
        " world"
      )
    )

    // --

    yChildrenIx.set(2)

    // 6 fixed (see above) + 2 from dynamicInserter + 3 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 11

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        sentinel,
        p of "z1/3",
        p of "z2/3",
        p of "z3/3",
        sentinel,
        " world"
      )
    )

    // --

    zChildrenIx.set(2)

    // 6 fixed (see above) + 2 from dynamicInserter + 2 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 10

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        sentinel,
        p of "z1/2",
        p of "z2/2",
        sentinel,
        " world"
      )
    )

    // --

    unmount()

    dynamicInserter = xChildInserter

    mount("onMountInsert SWITCH BACK to child <--:", el)

    // 6 fixed (see above) + 1 from dynamicInserter + 2 from zChildrenSignal
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 9

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x3",
        sentinel,
        p of "z1/2",
        p of "z2/2",
        sentinel,
        " world"
      )
    )

    assert(numModCalls == 1)
    assert(numBindCalls == 4)
    assert(numChildrenSignalCalls == 3)
  }

  it("onMountInsert switches between different types of inserters (streams)") {
    var numModCalls = 0
    var numBindCalls = 0
    var numChildrenStreamCalls = 0

    // --

    val xChildIx = new EventBus[Int]()

    val xChildStream = xChildIx.events.map { n =>
      numChildrenStreamCalls += 1
      span("x" + n)
    }

    // --

    val yChildrenIx = new EventBus[Int]

    val yChildrenStream = yChildrenIx.events.map { n =>
      Range.inclusive(1, n).map(i => div(s"y$i/$n"))
    }

    // --

    val xChildInserter = child <-- xChildStream

    val yChildrenInserter = children <-- yChildrenStream

    var dynamicInserter: Inserter = xChildInserter

    // --

    val el = div(
      "Hello ",
      Modifier { _ => numModCalls += 1 },
      onMountInsert { _ =>
        numBindCalls += 1
        dynamicInserter
      },
      " world"
    )

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        " world"
      )
    )

    // 4 fixed subs throughout this test, plus one pilot sub per content element (none yet):
    // - onMountInsert's sentinel's pilot subscription, and in that sentinel:
    //   - onMountInsert itself
    //   - dynamicInserter's sentinel's pilot subscription, and in that sentinel:
    //     - the dynamicInserter subscription itself
    // (Note: el's own pilotSubscription is owned by el's parent, not el itself)
    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 4

    // --

    xChildIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x1",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // --

    unmount()

    dynamicInserter = yChildrenInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x1",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // --

    yChildrenIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/1",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // --

    yChildrenIx.emit(2)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 6

    // -- unmount and re-mount: children <-- inserter elements are retained.

    unmount()

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 6

    // -- switching from `children <-- stream` with 2 elements to `child <-- stream`

    unmount()

    dynamicInserter = xChildInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 6

    // --

    xChildIx.emit(2)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x2",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // -- unmounting and re-mounting: child element is retained

    unmount()

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x2",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // -- switching back to children <-- stream

    unmount()

    dynamicInserter = yChildrenInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x2",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // --

    yChildrenIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/1",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // -- switch back to child <-- stream, but now children <-- inserter has only emitted a list of one child

    unmount()

    dynamicInserter = xChildInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/1",
        sentinel,
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    // --

    xChildIx.emit(3)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x3",
        " world"
      )
    )

    ReactiveElement.numDynamicSubscriptions(el, includeInserters = true) shouldBe 5

    assert(numModCalls == 1)
    assert(numBindCalls == 7)
    assert(numChildrenStreamCalls == 3) // due to new re-evaluation semantics of signals as of 0.15.0
  }

  it("onMountInsert switches from `children.command <--` to `child <--` (removes leftover command nodes)") {
    // Regression test for a content leak. `children.command <--` tracks its content nodes
    // in `InsertContext.extraNodesMap` (keyed by ref, like a plain `child <--` node) and
    // brackets its span with a trailing sentinel. A single-node inserter taking over the
    // same `onMountInsert` context finds those nodes via `removeOldChildNodesFromDOM` and
    // drops the trailing sentinel via `removeCommandTrailingSentinel`, removing the whole
    // span. (That the removed nodes are actually UNMOUNTED is verified in InserterTakeoverSpec.)

    val commandBus = new EventBus[CollectionCommand[Node]]
    val xChildIx = new EventBus[Int]

    val commandInserter = children.command <-- commandBus.events
    val xChildInserter = child <-- xChildIx.events.map(n => span("x" + n))

    var dynamicInserter: Inserter = commandInserter

    val el = div(
      "Hello ",
      onMountInsert { _ => dynamicInserter },
      " world"
    )

    mount(el)

    commandBus.writer.onNext(CollectionCommand.Append(div("c1")))
    commandBus.writer.onNext(CollectionCommand.Append(div("c2")))

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "c1",
        div of "c2",
        sentinel,
        " world"
      )
    )

    // -- switch to `child <--` and emit: the two command nodes must be gone.

    unmount()

    dynamicInserter = xChildInserter

    mount(el)

    xChildIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        span of "x1",
        " world"
      )
    )
  }

  it("onMountInsert switches between children and text <-- (streams)") {

    val xChildIx = new EventBus[Int]()

    val xChildTextStream = xChildIx.events.map("x" + _)

    // --

    val yChildrenIx = new EventBus[Int]

    val yChildrenStream = yChildrenIx.events.map { n =>
      Range.inclusive(1, n).map(i => div(s"y$i/$n"))
    }

    // --

    val xChildInserter = text <-- xChildTextStream

    val yChildrenInserter = children <-- yChildrenStream

    var dynamicInserter: Inserter = xChildInserter

    // --

    val el = div(
      "Hello ",
      onMountInsert { _ =>
        dynamicInserter
      },
      " world"
    )

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        " world"
      )
    )

    // --

    unmount()

    dynamicInserter = yChildrenInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        " world"
      )
    )

    // --

    yChildrenIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/1",
        sentinel,
        " world"
      )
    )

    // --

    yChildrenIx.emit(2)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        " world"
      )
    )

    // --

    unmount()

    dynamicInserter = xChildInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/2",
        div of "y2/2",
        sentinel,
        " world"
      )
    )

    // --

    xChildIx.emit(1)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        "x1",
        " world"
      )
    )

    // --

    xChildIx.emit(2)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        "x2",
        " world"
      )
    )

    // --

    unmount()

    dynamicInserter = yChildrenInserter

    mount(el)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        "x2",
        " world"
      )
    )

    // --

    yChildrenIx.emit(3)

    expectNode(
      div of (
        "Hello ",
        sentinel,
        sentinel,
        div of "y1/3",
        div of "y2/3",
        div of "y3/3",
        sentinel,
        " world"
      )
    )
  }

  it("onMountInsert lifecycle events order") { // https://github.com/raquo/Laminar/issues/188
    var count = 0

    val effects = mutable.Buffer[Effect[String]]()

    val el = div(
      onMountInsert { _ =>
        count += 1
        val thisIx = count
        effects += Effect(s"child-${thisIx}", "init")
        Seq(
          span(
            onMountUnmountCallback(
              mount = _ => {
                effects += Effect(s"child-${thisIx}", "mount")
              },
              unmount = _ => {
                effects += Effect(s"child-${thisIx}", "unmount")
              }
            ),
            s"Child ${thisIx}"
          )
        )
      }
    )

    expectNode(
      el.ref,
      div of (
        sentinel
      )
    )

    assertEquals(count, 0)
    assertEquals(effects.toList, Nil)

    // --

    mount(el)

    expectNode(
      div of (
        sentinel,
        span of "Child 1",
        sentinel
      )
    )

    assertEquals(count, 1)
    assertEquals(effects.toList,
      List(
        Effect("child-1", "init"),
        Effect("child-1", "mount")
      ))
    effects.clear()

    // --

    unmount()

    assertEquals(count, 1)
    assertEquals(
      effects.toList,
      List(
        Effect("child-1", "unmount")
      )
    )
    effects.clear()

    // --

    mount(el)

    expectNode(
      div of (
        sentinel,
        span of "Child 2",
        sentinel
      )
    )

    assertEquals(count, 2)
    assertEquals(
      effects.toList,
      List(
        Effect("child-2", "init"),
        Effect("child-2", "mount"),
      )
    )
    effects.clear()

    // --

    unmount()

    assertEquals(count, 2)
    assertEquals(
      effects.toList,
      List(
        Effect("child-2", "unmount")
      )
    )
    effects.clear()

    // --

    mount(el)

    expectNode(
      div of (
        sentinel,
        span of "Child 3",
        sentinel
      )
    )

    assertEquals(count, 3)
    assertEquals(
      effects.toList,
      List(
        Effect("child-3", "init"),
        Effect("child-3", "mount"),
      )
    )
    effects.clear()
  }

  it("children lifecycle events order") { // https://github.com/raquo/Laminar/issues/188

    val effects = mutable.Buffer[Effect[String]]()

    def makeChild(thisIx: Int) = {
      span(
        onMountUnmountCallback(
          mount = _ => {
            effects += Effect(s"child-${thisIx}", "mount")
          },
          unmount = _ => {
            effects += Effect(s"child-${thisIx}", "unmount")
          }
        ),
        s"Child ${thisIx}"
      )
    }

    val child1 = makeChild(1)
    val child2 = makeChild(2)
    val child3 = makeChild(3)
    val child4 = makeChild(4)

    val childrenVar = Var(List(child1, child2))

    val el = div(
      children <-- childrenVar
    )

    mount(el)

    expectNode(
      el.ref,
      div of (
        sentinel,
        span of "Child 1",
        span of "Child 2",
        sentinel,
      )
    )

    assertEquals(effects.toList,
      List(
        Effect("child-1", "mount"),
        Effect("child-2", "mount"),
      ))
    effects.clear()

    // --

    unmount()

    assertEquals(
      effects.toList,
      List(
        Effect("child-1", "unmount"),
        Effect("child-2", "unmount"),
      )
    )
    effects.clear()

    // --

    childrenVar.set(List(child3, child4))

    mount(el)

    expectNode(
      div of (
        sentinel,
        span of "Child 3",
        span of "Child 4",
        sentinel,
      )
    )

    assertEquals(
      effects.toList,
      List(
        Effect("child-3", "mount"),
        Effect("child-4", "mount"),
      )
    )
    effects.clear()
  }

  it("onFocusMount") {

    val el = div(
      onMountFocus, // I'd love to avoid this line compiling, but I can't.
      input(defaultValue("Your name "), onMountFocus),
      textArea(defaultValue("Your name "), onMountFocus)
    )

    mount(el)
  }

  it("onMountCallback ignoreAlreadyMounted=true") {
    var numMounts = 0
    var numUnmounts = 0

    val el = div(
      "Hello",
      onUnmountCallback(_ => numUnmounts += 1)
    )

    assert(numMounts == 0)
    assert(numUnmounts == 0)

    // --

    mount(el)

    assert(numMounts == 0)
    assert(numUnmounts == 0)

    // --

    el.amend(
      onMountCallback(_ => numMounts += 1, ignoreAlreadyMounted = true)
    )

    assert(numMounts == 0) // !!!
    assert(numUnmounts == 0)

    // --

    unmount()

    assert(numMounts == 0)
    assert(numUnmounts == 1)

    numUnmounts = 0

    // --

    mount(el)

    assert(numMounts == 1)
    assert(numUnmounts == 0)

    numMounts = 0

    // --

    unmount()

    assert(numMounts == 0)
    assert(numUnmounts == 1)

    numUnmounts = 0
  }

  it("Element lifecycle owners can not be used after unmount") {

    var cleanedCounter = 0

    var log = List[Int]()
    val bus = new EventBus[Int]
    val observer = Observer[Int](ev => log = log :+ ev)

    var internalOwner: Owner = null

    val el = sectionTag(
      idAttr := "fullSection",
      mainTag(
        div(
          "Hello",
          className := "divClass",
          span(
            idAttr := "someSpan",
            className := "spanClass",
            onMountCallback(ctx => {
              internalOwner = ctx.owner
              bus.events.addObserver(observer)(using ctx.owner)
            })
          )
        )
      )
    )

    mount(el)

    log shouldBe Nil

    // --

    bus.writer.onNext(1)
    log shouldBe List(1)

    bus.writer.onNext(2)
    log shouldBe List(1, 2)

    log = Nil

    // --

    unmount("unmount el")

    bus.writer.onNext(3)

    log shouldBe Nil

    // --

    val caught = intercept[Exception] {
      bus.events.addObserver(observer)(using internalOwner)
    }
    assert(caught.getMessage == "Attempting to use owner of unmounted `element`: section#fullSection > main > div.divClass > span#someSpan")

    bus.writer.onNext(4)

    log shouldBe Nil
  }

}
