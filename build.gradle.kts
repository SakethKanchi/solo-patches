allprojects {
    version = providers.gradleProperty("releaseVersion")
        .orElse(providers.environmentVariable("CI_COMMIT_TAG").map { it.removePrefix("v") })
        .orElse("1.0.0-beta.1")
        .get()
}
