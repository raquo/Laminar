package com.raquo.laminar.tests

import com.raquo.laminar.api.L._
import com.raquo.laminar.fixtures.AsyncComponent
import com.raquo.laminar.tags.CustomHtmlTag
import com.raquo.laminar.utils.{AsyncUnitSpec, EventTracker}
import org.scalajs.dom

import scala.concurrent.Promise
import scala.scalajs.js
import scala.scalajs.js.JSConverters._

/** `onMountInsert` on a web component that is ready once a real promise resolves, like Lit's
  * `updateComplete`, with no test hooks into readiness. See [[OnMountInsertAsyncSpec]] for
  * the detailed behaviour.
  */
class OnMountInsertAsyncPromiseSpec extends AsyncUnitSpec {

  it("a new inserter on every mount takes over the previous one's parked content once updateComplete resolves") {
    AsyncComponent.register()
    val tracker = new EventTracker
    val bus = new EventBus[String]
    val tag = new CustomHtmlTag[dom.html.Element](AsyncComponent.tagName)
    val host = tag(onMountInsert(_ => child <-- bus.events.map(tracker.createDiv(_))))

    // Like Lit: `updateComplete` is a promise that resolves once the element has rendered.
    var updateComplete = Promise[Unit]()
    def startUpdate(): Unit = {
      updateComplete = Promise[Unit]()
      host.ref.asInstanceOf[js.Dynamic].updateComplete = updateComplete.future.toJSPromise
    }

    startUpdate()
    mount(host)
    tracker.assertNoEvents
    updateComplete.success(())

    delay {
      withClue("host is ready, and its inserter renders a:") {
        bus.emit("a")
        tracker.assertEvents(
          _.elementCreated("a"),
          _.mounted("a")
        ).clear()
      }
      withClue("host remounts, and an event comes before it's ready: nothing happens:") {
        unmount()
        tracker.assertEvents(_.unmounted("a")).clear()
        startUpdate()
        mount(host)
        bus.emit("b")
        tracker.assertNoEvents.clear()
        expectNode(tag.of(sentinel, sentinel, div of "a"))
      }
      updateComplete.success(())
    }.flatMap { _ =>
      delay {
        withClue("host is ready: the new inserter takes over a, which mounts, then renders c in its place:") {
          tracker.assertEvents(_.mounted("a")).clear()
          expectNode(tag.of(sentinel, sentinel, div of "a"))
          bus.emit("c")
          tracker.assertEvents(
            _.elementCreated("c"),
            _.unmounted("a"),
            _.mounted("c")
          ).clear()
          expectNode(tag.of(sentinel, sentinel, div of "c"))
        }
        unmount()
        succeed
      }
    }
  }
}
