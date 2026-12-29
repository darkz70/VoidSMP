// The root project only aggregates the two independent Fabric mods.
tasks.register("build") {
    group = "build"
    description = "Builds the VDSLoader server and client mods."
    dependsOn(":server:build", ":client:build")
}
