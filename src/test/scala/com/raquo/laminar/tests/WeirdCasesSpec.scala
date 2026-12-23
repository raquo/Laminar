package com.raquo.laminar.tests

import com.raquo.airstream.core.Transaction
import com.raquo.airstream.ownership.ManualOwner
import com.raquo.domtestutils.matching.ExpectedNode
import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.AirstreamFixtures.Effect
import com.raquo.laminar.fixtures.TestableOwner
import com.raquo.laminar.nodes.ReactiveElement
import com.raquo.laminar.utils.UnitSpec
import org.scalajs.dom

import scala.collection.mutable

/** These tests verify Laminar's behaviour in weird cases.
  *
  * DO NOT look into these test for inspiration for how to do things in Laminar.
  *
  * Every test will have a quick note on how to do achieve the same result better.
  */
class WeirdCasesSpec extends UnitSpec {

  // - Similar problem was described in https://github.com/raquo/Laminar/issues/47
  // - This used to be a problem because pre-v0.8 the mount event system used EventBus-es for mount event propagation

  /** See https://github.com/raquo/Laminar/issues/11 for a better approach
    * (basically, use `text <--` instead of nested observables)
    */
  it("nested, synchronously dependent observables work as expected for some reason") {

    val bus = new EventBus[Int]

    mount(
      div(
        "hello",
        child <-- bus.events.map(num =>
          span(
            s"num: $num",
            child <-- bus.events.map(innerNum => articleTag(s"innerNum: $innerNum"))
          )
        )
      )
    )

    expectNode(div.of("hello", sentinel))

    bus.writer.onNext(1)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 1",
          sentinel,
          articleTag of "innerNum: 1"
        )
      )
    )

    bus.writer.onNext(2)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 2",
          sentinel,
          articleTag of "innerNum: 2"
        )
      )
    )
  }

  it("nested, synchronously dependent signals work as expected") {

    val bus = new EventBus[Int]
    val signal = bus.events.startWith(0)

    mount(
      div(
        "hello",
        child <-- signal.map(num =>
          span(
            s"num: $num",
            child <-- signal.map(innerNum => articleTag(s"innerNum: $innerNum"))
          )
        )
      )
    )

    expectNode(div.of(
      "hello",
      sentinel,
      span.of(
        "num: 0",
        sentinel,
        articleTag of "innerNum: 0"
      )
    ))

    // --

    bus.writer.onNext(1)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 1",
          sentinel,
          articleTag of "innerNum: 1"
        )
      )
    )

    // --

    bus.writer.onNext(2)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 2",
          sentinel,
          articleTag of "innerNum: 2"
        )
      )
    )
  }

  it("nested, synchronously dependent observables work as expected (outer stream, inner signal)") {

    val bus = new EventBus[Int]
    val signal = bus.events.startWith(0)

    mount(
      div(
        "hello",
        child <-- bus.events.map(num =>
          span(
            s"num: $num",
            child <-- signal.map(innerNum => articleTag(s"innerNum: $innerNum"))
          )
        )
      )
    )

    expectNode(div.of("hello", sentinel))

    // --

    bus.writer.onNext(1)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 1",
          sentinel,
          articleTag of "innerNum: 1"
        )
      )
    )

    // --

    bus.writer.onNext(2)

    expectNode(
      div.of(
        "hello",
        sentinel,
        span.of(
          "num: 2",
          sentinel,
          articleTag of "innerNum: 2"
        )
      )
    )
  }

  it("TransferableSubscription.setOwner does not break when changing owner to the same owner") {

    // This sequence tests a very specific bug in TransferableSubscription.setOwner:
    // in `re-mount:`, delta element would end up inactive because its subscription
    // would have been killed during `setOwner`, and it never obtained a new one.
    // Honestly I'm not sure why, but it must have something to do with the timing.
    // During activation and deactivation the code that executes on activation and
    // deactivation can see temporary inconsistencies between the activation states
    // of the owner and its subscriptions.
    //
    // If you remove "if (maybeCurrentOwner.contains(nextOwner)) {" check in Airstream,
    // this test should fail (unless we have since added a similar check on laminar side).

    val nikita = span("Nikita")

    val nameVar = Var[List[Span]](nikita :: Nil)

    val signal = nameVar.signal

    val el = div(
      "Hello ",
      children <-- signal,
      " world"
    )

    withClue("before first mount:") {
      expectNode(
        el.ref,
        div.of(
          "Hello ",
          sentinel,
          " world"
        )
      )
    }

    assert(!ReactiveElement.isActive(el))
    assert(!ReactiveElement.isActive(nikita))

    withClue("first mount:") {
      mount(el)

      expectNode(div.of(
        "Hello ",
        sentinel,
        span.of("Nikita"),
        sentinel,
        " world"
      ))

      assert(ReactiveElement.isActive(el))
      assert(ReactiveElement.isActive(nikita))
    }

    val alpha = span("Alpha")
    val bravo = span("Bravo")
    val charlie = span("Charlie")
    val delta = span("Delta")
    val eagle = span("Eagle")

    withClue("first mounted event:") {
      nameVar.writer.onNext(alpha :: bravo :: charlie :: delta :: eagle :: Nil)

      expectNode(div.of(
        "Hello ",
        sentinel,
        span.of("Alpha"),
        span.of("Bravo"),
        span.of("Charlie"),
        span.of("Delta"),
        span.of("Eagle"),
        sentinel,
        " world"
      ))

      assert(ReactiveElement.isActive(el))
      assert(ReactiveElement.isActive(alpha))
      assert(ReactiveElement.isActive(bravo))
      assert(ReactiveElement.isActive(charlie))
      assert(ReactiveElement.isActive(delta))
      assert(ReactiveElement.isActive(eagle))

      assert(!ReactiveElement.isActive(nikita))
    }

    val john = span("John")
    val tor = span("Tor")
    unmount()

    withClue("unmounted event with other obs:") {

      val owner = new TestableOwner
      signal.foreach(_ => ())(using owner)
      nameVar.writer.onNext(john :: alpha :: delta :: bravo :: tor :: Nil)
      owner.killSubscriptions()

      expectNode(
        el.ref,
        div.of(
          "Hello ",
          sentinel,
          span.of("Alpha"),
          span.of("Bravo"),
          span.of("Charlie"),
          span.of("Delta"),
          span.of("Eagle"),
          sentinel,
          " world"
        )
      )

      assert(!ReactiveElement.isActive(el))
      assert(!ReactiveElement.isActive(alpha))
      assert(!ReactiveElement.isActive(bravo))
      assert(!ReactiveElement.isActive(charlie))
      assert(!ReactiveElement.isActive(delta))
      assert(!ReactiveElement.isActive(eagle))

      assert(!ReactiveElement.isActive(john))
      assert(!ReactiveElement.isActive(tor))
    }

    withClue("re-mount:") {

      mount(el, "re-mount...")

      expectNode(div.of(
        "Hello ",
        sentinel,
        span.of("John"),
        span.of("Alpha"),
        span.of("Delta"),
        span.of("Bravo"),
        span.of("Tor"),
        sentinel,
        " world"
      ))

      assert(ReactiveElement.isActive(john))
      assert(ReactiveElement.isActive(alpha))
      assert(ReactiveElement.isActive(delta))
      assert(ReactiveElement.isActive(bravo))
      assert(ReactiveElement.isActive(tor))

      assert(!ReactiveElement.isActive(nikita))
      assert(!ReactiveElement.isActive(charlie))
      assert(!ReactiveElement.isActive(eagle))
    }

    val elan = span("Elan")

    withClue("first event after re-mounting:") {

      nameVar.writer.onNext(tor :: delta :: bravo :: alpha :: elan :: john :: Nil)

      expectNode(div.of(
        "Hello ",
        sentinel,
        span.of("Tor"),
        span.of("Delta"),
        span.of("Bravo"),
        span.of("Alpha"),
        span.of("Elan"),
        span.of("John"),
        sentinel,
        " world"
      ))
    }

    assert(ReactiveElement.isActive(tor))
    assert(ReactiveElement.isActive(delta))
    assert(ReactiveElement.isActive(bravo))
    assert(ReactiveElement.isActive(alpha))
    assert(ReactiveElement.isActive(elan))
    assert(ReactiveElement.isActive(john))

    assert(!ReactiveElement.isActive(nikita))
    assert(!ReactiveElement.isActive(charlie))
    assert(!ReactiveElement.isActive(eagle))
  }

  it("TransferableSubscription.setOwner but more elaborate") {

    // This is of the other TransferableSubscription.setOwner test, but with more confounding stuff
    // - Ultimately it tests for the same problem, just more painfully

    // @Note these tests detected more activation / deactivation bugs,
    //   so DO NOT REMOVE THESE TESTS even if the immediate subscription issue becomes irrelevant.

    // @Note if this test fails with cryptic mount / unmount related errors, add isActive assertions of in

    val nikita = span("Nikita")

    val nameVar = Var[List[Span]](nikita :: Nil)

    val signal = nameVar.signal

    // make a "copy" of each element, we can't put the same element twice into the dom
    val copyStream = signal.updates.map(_.map(el => span(el.ref.textContent)))

    val el = div(
      "Hello ",
      onMountInsert { _ =>
        children <-- signal
      },
      onMountInsert { _ => children <-- copyStream },
      " world"
    )

    withClue("before first mount:") {
      expectNode(
        el.ref,
        div.of(
          "Hello ",
          sentinel,
          sentinel,
          " world"
        )
      )
    }

    assert(!ReactiveElement.isActive(el))
    assert(!ReactiveElement.isActive(nikita))

    withClue("first mount:") {
      mount(el)

      expectNode(div.of(
        "Hello ",
        sentinel,
        sentinel,
        span.of("Nikita"),
        sentinel,
        sentinel,
        sentinel,
        " world"
      ))

      assert(ReactiveElement.isActive(el))
      assert(ReactiveElement.isActive(nikita))
    }

    val alpha = span("Alpha")
    val bravo = span("Bravo")
    val charlie = span("Charlie")
    val delta = span("Delta")
    val eagle = span("Eagle")

    withClue("first mounted event:") {
      nameVar.writer.onNext(alpha :: bravo :: charlie :: delta :: eagle :: Nil)

      expectNode(div.of(
        "Hello ",
        sentinel,
        sentinel,
        span.of("Alpha"),
        span.of("Bravo"),
        span.of("Charlie"),
        span.of("Delta"),
        span.of("Eagle"),
        sentinel,
        sentinel,
        sentinel,
        span.of("Alpha"),
        span.of("Bravo"),
        span.of("Charlie"),
        span.of("Delta"),
        span.of("Eagle"),
        sentinel,
        " world"
      ))

      // @TODO[Test] we don't have references to stream elements handy so we don't test those yet

      assert(ReactiveElement.isActive(el))
      assert(ReactiveElement.isActive(alpha))
      assert(ReactiveElement.isActive(bravo))
      assert(ReactiveElement.isActive(charlie))
      assert(ReactiveElement.isActive(delta))
      assert(ReactiveElement.isActive(eagle))

      assert(!ReactiveElement.isActive(nikita))
    }

    val axel = span("Axel")
    val dick = span("Dick")
    val eric = span("Eric")

    withClue("first unmounted event") {

      unmount()

      // Var updates, but element won't be populated until re-mounted
      nameVar.writer.onNext(axel :: alpha :: delta :: dick :: bravo :: eric :: Nil)

      expectNode(
        el.ref,
        div.of(
          "Hello ",
          sentinel,
          sentinel,
          span.of("Alpha"),
          span.of("Bravo"),
          span.of("Charlie"),
          span.of("Delta"),
          span.of("Eagle"),
          sentinel,
          sentinel,
          sentinel,
          span.of("Alpha"),
          span.of("Bravo"),
          span.of("Charlie"),
          span.of("Delta"),
          span.of("Eagle"),
          sentinel,
          " world"
        )
      )

      assert(!ReactiveElement.isActive(el))
      assert(!ReactiveElement.isActive(alpha))
      assert(!ReactiveElement.isActive(bravo))
      assert(!ReactiveElement.isActive(charlie))
      assert(!ReactiveElement.isActive(delta))
      assert(!ReactiveElement.isActive(eagle))
    }

    val john = span("John")
    val tor = span("Tor")

    withClue("unmounted event with other obs:") {

      // Important, we check that updateChildren logic can handle this scenario - observable getting ahead of the DOM
      val owner = new TestableOwner
      signal.foreach(_ => ())(using owner)
      copyStream.foreach(_ => ())(using owner)
      nameVar.writer.onNext(john :: alpha :: delta :: bravo :: tor :: Nil)
      owner.killSubscriptions()

      expectNode(
        el.ref,
        div.of(
          "Hello ",
          sentinel,
          sentinel,
          span.of("Alpha"),
          span.of("Bravo"),
          span.of("Charlie"),
          span.of("Delta"),
          span.of("Eagle"),
          sentinel,
          sentinel,
          sentinel,
          span.of("Alpha"),
          span.of("Bravo"),
          span.of("Charlie"),
          span.of("Delta"),
          span.of("Eagle"),
          sentinel,
          " world"
        )
      )

      assert(!ReactiveElement.isActive(el))
      assert(!ReactiveElement.isActive(alpha))
      assert(!ReactiveElement.isActive(bravo))
      assert(!ReactiveElement.isActive(charlie))
      assert(!ReactiveElement.isActive(delta))
      assert(!ReactiveElement.isActive(eagle))

      assert(!ReactiveElement.isActive(john))
      assert(!ReactiveElement.isActive(tor))
    }

    withClue("re-mount:") {

      mount(el, "re-mount...")

      expectNode(div.of(
        "Hello ",
        sentinel,
        sentinel,
        span.of("John"),
        span.of("Alpha"),
        span.of("Delta"),
        span.of("Bravo"),
        span.of("Tor"),
        sentinel,
        sentinel,
        sentinel,
        // remember, these are from copyStream – so those are copies.
        span.of("Alpha"),
        span.of("Bravo"),
        span.of("Charlie"),
        span.of("Delta"),
        span.of("Eagle"),
        sentinel,
        " world"
      ))

      assert(ReactiveElement.isActive(john))
      assert(ReactiveElement.isActive(alpha))
      assert(ReactiveElement.isActive(delta))
      assert(ReactiveElement.isActive(bravo))
      assert(ReactiveElement.isActive(tor))

      assert(!ReactiveElement.isActive(nikita))
      assert(!ReactiveElement.isActive(charlie))
      assert(!ReactiveElement.isActive(eagle))
      assert(!ReactiveElement.isActive(axel))
      assert(!ReactiveElement.isActive(dick))
      assert(!ReactiveElement.isActive(eric))
    }

    val elan = span("Elan")

    withClue("first event after re-mounting:") {

      nameVar.writer.onNext(tor :: delta :: bravo :: alpha :: elan :: john :: Nil)

      expectNode(div.of(
        "Hello ",
        sentinel,
        sentinel,
        span.of("Tor"),
        span.of("Delta"),
        span.of("Bravo"),
        span.of("Alpha"),
        span.of("Elan"),
        span.of("John"),
        sentinel,
        sentinel,
        sentinel,
        span.of("Tor"),
        span.of("Delta"),
        span.of("Bravo"),
        span.of("Alpha"),
        span.of("Elan"),
        span.of("John"),
        sentinel,
        " world"
      ))
    }

    assert(ReactiveElement.isActive(tor))
    assert(ReactiveElement.isActive(delta))
    assert(ReactiveElement.isActive(bravo))
    assert(ReactiveElement.isActive(alpha))
    assert(ReactiveElement.isActive(elan))
    assert(ReactiveElement.isActive(john))

    assert(!ReactiveElement.isActive(nikita))
    assert(!ReactiveElement.isActive(charlie))
    assert(!ReactiveElement.isActive(eagle))
    assert(!ReactiveElement.isActive(axel))
    assert(!ReactiveElement.isActive(dick))
    assert(!ReactiveElement.isActive(eric))
  }

  // Laminar version of https://github.com/raquo/Airstream/issues/144
  // See StartEventOrderSpec and MergeStreamStartTransactionOrderSpec in Airstream.
  it("MergeStream order inside new Transaction – Airstream #144") {
    val effects = mutable.Buffer[Effect[Int]]()

    Transaction { _ =>
      val owner = new ManualOwner
      val stream1 = EventStream.fromValue(1).map(Effect.log("stream1", effects))
      val stream2 = EventStream.fromValue(2).map(Effect.log("stream2", effects))

      val mergeStream = EventStream.merge(stream1, stream2)

      stream2.foreach(_ => ())(using owner)

      mergeStream.foreach(v => effects += Effect("mergeStream", v))(using owner)
    }

    // stream2 was started first, so its event is sent first
    effects.toList shouldBe List(
      Effect("stream2", 2),
      Effect("mergeStream", 2),
      Effect("stream1", 1),
      Effect("mergeStream", 1)
    )
  }
}
