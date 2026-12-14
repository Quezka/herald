plugins {
    id("com.android.application") version "9.5.3" apply false
    // agp 9 = built-in kotlin ; this line pins kgp ver <- appfunctions need stdlib >= 2.2.20
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
    id("com.google.devtools.ksp") version "2.3.15" apply false
}
