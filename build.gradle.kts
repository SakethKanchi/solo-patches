allprojects {
    version = providers.gradleProperty("releaseVersion")
        .orElse("1.0.8")
        .get()
}
