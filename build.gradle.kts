allprojects {
    version = providers.gradleProperty("releaseVersion")
        .orElse("1.3.3")
        .get()
}
