
plugins {
    id("com.gtnewhorizons.gtnhconvention")
}

apply(from = "https://raw.githubusercontent.com/AngelicIndustries/67minecraft-gradle-publish/${property("publish67ScriptTag")}/67minecraft-publish.gradle.kts")

// Writes META-INF/depensurer.json from the depensurer.* properties. -PdepEnsurerDir=../DepEnsurer uses a local
// checkout of Dep Ensurer instead of the published one.
val depEnsurerDir = providers.gradleProperty("depEnsurerDir").orNull
apply(
    from = depEnsurerDir?.let { "$it/depensurer.gradle.kts" }
        ?: "https://raw.githubusercontent.com/AngelicIndustries/DepEnsurer/${property("depensurer.version")}/depensurer.gradle.kts",
)
