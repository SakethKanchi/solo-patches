allprojects {
    version = providers.gradleProperty("releaseVersion")
        .orElse("1.1.0")
        .get()
}
