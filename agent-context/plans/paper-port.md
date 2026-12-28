# Paper port

Keep the parser, group transitions, BlueMap rendering, queues and region files.
Replace Fabric hooks with Paper listeners that inspect committed sign state on
the main thread. Resolve worlds using the Paper BlueMap adapter. Read map masks
from BlueMap's plugin directory. Keep server policy and custom layers external.
Run upstream tests plus adapter checks and package with Java 25 for Paper 26.3.
