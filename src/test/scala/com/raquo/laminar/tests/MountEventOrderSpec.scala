package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.utils.UnitSpec

import scala.collection.mutable

/** For the big picture, see https://github.com/raquo/Airstream/blob/master/notes/onStart-batching-vs-ordering.md
  *
  * When an element is mounted, the events that its streams emit on start are sent after
  * all of its subscriptions are activated, in the order in which they were fired. So,
  * each subscription sees the effects of the previous ones. The exceptions are explained
  * below.
  *
  * For more cases, see StartEventOrderSpec in Airstream.
  */
class MountEventOrderSpec extends UnitSpec {

  it("event emitted on start is sent after a Var update made by an earlier mount hook") {

    val state = Var("initial")

    val el = div(
      onMountCallback(_ => state.set("loading")),
      EventStream.fromValue("loaded") --> state,
      text <-- state
    )

    // Repeat, to check that re-mounting works the same
    for (_ <- 1 to 2) {
      mount(el)
      state.now() shouldBe "loaded"
      expectNode(div.of(sentinel, "loaded"))
      unmount()
    }
  }

  it("subscriptions see the Var updates made by the previous ones") {

    val state = Var(0)
    val log = mutable.Buffer[Int]()

    val el = div(
      EventStream.fromValue(1) --> (n => state.set(state.now() + n)),
      EventStream.fromValue(10) --> (n => state.set(state.now() + n)),
      EventStream.fromValue(()) --> (_ => log += state.now()),
      EventStream.fromValue(()).sample(state) --> (log += _),
      text <-- state
    )

    mount(el)

    log.toList shouldBe List(11, 11)
    expectNode(div.of(sentinel, "11"))
  }

  it("the number of events that a stream emits doesn't affect the order of subscriptions") {

    val log = mutable.Buffer[Int]()

    mount(
      div(
        EventStream.fromSeq(List(1, 2)) --> (log += _),
        EventStream.fromValue(3) --> (log += _)
      )
    )

    log.toList shouldBe List(1, 2, 3)
  }

  // `toStream` and restarted `updates` catch up with their signals before any new events,
  // and before any Var updates, even if those were made earlier. This can be surprising,
  // but it's consistent. See the same tests in Airstream's StartEventOrderSpec.

  /** Mount an element that sets the status to "loading", and then binds the status to
    * something. Returns the resulting status.
    */
  private def getStatusAfterMount(bindTo: Var[String] => Modifier[HtmlElement]): String = {
    val status = Var("initial")
    mount(
      div(
        onMountCallback(_ => status.set("loading")),
        bindTo(status),
        text <-- status
      )
    )
    expectNode(div.of(sentinel, status.now()))
    unmount()
    status.now()
  }

  it("toStream emits before a Var update made by an earlier mount hook, but its signal doesn't") {
    val cached = Var("loaded")
    getStatusAfterMount(cached.signal.toStream --> _) shouldBe "loading"
    getStatusAfterMount(cached.signal --> _) shouldBe "loaded"
  }

  it("restarted updates emit before a Var update made by an earlier mount hook") {
    val cached = Var("initial")
    val updates = cached.signal.updates

    // Start and stop `updates`, then update the signal, so that `updates` has
    // a missed value to emit when it's restarted.
    mount(div(updates --> (_ => ())))
    unmount()
    cached.set("loaded")

    getStatusAfterMount(updates --> _) shouldBe "loading"
  }
}
