addSbtPlugin("org.scala-js" % "sbt-scalajs" % "1.22.0")

addSbtPlugin("com.github.sbt" % "sbt-ci-release" % "1.11.2")

addSbtPlugin("com.github.sbt" % "sbt-git" % "2.1.0")

addSbtPlugin("org.scalameta" % "sbt-scalafmt" % "2.6.1")

addSbtPlugin("com.raquo" % "sbt-wingnuts" % "0.3.0")

addSbtPlugin("com.raquo" % "sbt-wingnuts-scalajs" % "0.3.0")

addSbtPlugin("com.raquo" % "sbt-wingnuts-dynver" % "0.3.0")

libraryDependencies += "org.scala-js" %% "scalajs-env-jsdom-nodejs" % "1.1.1"
