package com.raquo.laminar.modifiers

import scala.annotation.implicitNotFound

/** Evidence that a `Collection` is a sequence of items that Laminar can render
  * or apply, in every context that accepts a collection, including `children <--`.
  *
  * Built-in instances live in [[RenderableCollection]]'s companion object.
  * To support your own sequence type, define a `RenderableSeq` instance for it.
  *
  * `Option` and `js.UndefOr` are [[RenderableCollection]]-s but not `RenderableSeq`-s:
  * for an optional child, use `child.maybe <--` instead of `children <--`.
  */
// #TODO[API] - this seems similar to trait Splittable in Airstream – should we try to unify these? Perhaps in com.raquo.ew? Name SeqLike? Do they handle mutable values the same?
// #TODO[Naming] - LSeq + RenderableSeq?   RenderableSeq + IsRenderableSeq? // #nc
@implicitNotFound("Implicit instance of RenderableSeq[${Collection}] not found. To use `${Collection}`, convert it to one of the supported collections, or define an implicit RenderableSeq[${Collection}] instance for it (see \"Rendering Custom Collections\" in Laminar docs). For Option / js.UndefOr in `children <--`, use `child.maybe <--` instead.")
trait RenderableSeq[-Collection[_]] extends RenderableCollection[Collection]
