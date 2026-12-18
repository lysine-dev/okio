package okio

import de.infix.testBalloon.framework.core.TestCompartment
import de.infix.testBalloon.framework.core.TestSession

class ModuleTestSession : TestSession(defaultCompartment = { TestCompartment.Concurrent })
