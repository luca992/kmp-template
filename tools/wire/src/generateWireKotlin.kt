package org.example.app.tools.wire

import com.squareup.wire.WireLogger
import com.squareup.wire.kotlin.RpcCallStyle
import com.squareup.wire.kotlin.RpcRole
import com.squareup.wire.schema.KotlinTarget
import com.squareup.wire.schema.Location
import com.squareup.wire.schema.SchemaLoader
import com.squareup.wire.schema.WireRun
import okio.FileSystem
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

/**
 * Generates Kotlin from the `.proto` files in [protoDir] into [outputDir]: a class for each message, for each service
 * the interface and gRPC implementation a client calls, and, with [WireSettings.generateServerInterfaces], the
 * interface a server implements. Wire's generated code runs on every platform.
 */
@OptIn(ExperimentalPathApi::class)
@Suppress("unused") // Called by the toolchain, as plugin.yaml declares.
@TaskAction
fun generateWireKotlin(
    @Input protoDir: Path,
    @Output outputDir: Path,
    settings: WireSettings,
) {
    outputDir.deleteRecursively()
    val sources = listOf(Location.get(protoDir.toString()))
    val out = outputDir.toString()
    // Explicit streaming calls give a server-streaming method its own call type, which says what the server sends.
    val clients = KotlinTarget(outDirectory = out, rpcRole = RpcRole.CLIENT, exclusive = false, explicitStreamingCalls = true)
    val servers = if (settings.generateServerInterfaces) {
        // Services only: the client target already generates the messages they use.
        listOf(KotlinTarget(outDirectory = out, rpcRole = RpcRole.SERVER, rpcCallStyle = RpcCallStyle.SUSPENDING, includes = serviceNames(sources)))
    } else {
        emptyList()
    }
    WireRun(sourcePath = sources, targets = listOf(clients) + servers).execute(FileSystem.SYSTEM, WireLogger.NONE)
}

private fun serviceNames(sources: List<Location>): List<String> {
    val schema = SchemaLoader(FileSystem.SYSTEM).apply { initRoots(sources) }.loadSchema()
    return schema.protoFiles.flatMap { it.services }.map { it.type.toString() }
}
