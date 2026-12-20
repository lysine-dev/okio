package okio

import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.TestSession
import de.infix.testBalloon.framework.core.testPlatform
import de.infix.testBalloon.framework.core.testScope

@Suppress("unused")
class ModuleTestSession : TestSession(
  testConfig = DefaultConfiguration.testScope(isEnabled = false), // Okio does not use coroutines
  defaultCompartment = {
    if (testPlatform.parallelism > 1) TestCompartment.Concurrent else TestCompartment.Sequential
  },
)
