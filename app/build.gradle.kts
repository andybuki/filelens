plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.play.publisher)
    alias(libs.plugins.kover)
}

android {
    namespace = "app.com.filelens"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.com.filelens"
        minSdk = 26
        targetSdk = 36
        versionCode = 23
        versionName = "1.2.4"
    }

    // Two distribution channels built from the same sources:
    //  - play:   Google Play build (in-app review via Play Core, Roboto served by
    //            the Google Fonts provider in Play services). Unchanged behaviour.
    //  - fdroid: free-software-only build for F-Droid. No Play Core / Play
    //            services code; fonts are bundled in the APK instead.
    // Flavour-specific code lives in src/play/ and src/fdroid/.
    flavorDimensions += "distribution"
    productFlavors {
        create("play") {
            dimension = "distribution"
            isDefault = true
        }
        create("fdroid") {
            dimension = "distribution"
        }
    }

    // The "dependency metadata" block AGP embeds in APKs is encrypted with a
    // Google key and cannot be inspected; F-Droid asks apps to turn it off.
    // Play receives an AAB (includeInBundle stays on), so the Play build is
    // unaffected.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = true
    }

    // Gradle Play Publisher: only the "play" flavour publishes (see play {}).
    playConfigs {
        register("play") {
            enabled.set(true)
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    packaging {
        resources {
            // smbj's Bouncy Castle and jsch both ship duplicate META-INF entries;
            // pick first / drop signing manifests so the merge step succeeds.
            excludes += setOf(
                "META-INF/versions/**/OSGI-INF/MANIFEST.MF",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/license.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "META-INF/notice.txt",
                "META-INF/ASL2.0",
                "META-INF/*.kotlin_module",
                "META-INF/INDEX.LIST",
                "META-INF/io.netty.versions.properties"
            )
            pickFirsts += setOf(
                "META-INF/services/**"
            )
        }
    }
}

play {
    // Publishing is only meaningful for the "play" flavour; it is switched off
    // globally here and re-enabled for that flavour in playConfigs below, so
    // the fdroid variants get no publish tasks and never need credentials.
    enabled.set(false)
    // Service-account JSON injected by CI (PLAY_SERVICE_ACCOUNT_JSON secret) or
    // dropped into app/play-service-account.json locally. Kept out of git via
    // the root .gitignore.
    serviceAccountCredentials.set(rootProject.file("app/play-service-account.json"))
    defaultToAppBundles.set(true)
    // Start on the internal track as a draft; flip to "production" and
    // releaseStatus = COMPLETED once the listing is verified in the console.
    track.set("internal")
    releaseStatus.set(com.github.triplet.gradle.androidpublisher.ReleaseStatus.DRAFT)
    // Listing source-of-truth lives in app/src/main/play/. publishListing
    // pushes title/description/graphics; publishReleaseNotes pushes the
    // per-locale production.txt files; publishBundle uploads the AAB.
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.window.size)
    // Downloadable Google Fonts go through Play services: Play build only.
    // The fdroid flavour bundles the font files (src/fdroid/res/font).
    "playImplementation"(libs.androidx.compose.ui.text.google.fonts)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.commons.compress)
    implementation(libs.xz)
    // RAR browsing (junrar, UnRAR licence): Play build only. F-Droid does not
    // accept the UnRAR licence; the fdroid flavour has a stub RarEntryNode.
    "playImplementation"(libs.junrar)

    implementation(libs.commons.net)
    implementation(libs.jsch)
    implementation(libs.smbj)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.appcompat)
    implementation(libs.play.review.ktx)
    // PDF metadata stripping for Safe Share (Apache-2.0). Bouncy Castle is only
    // needed for encrypted/signed PDFs, which CleanCopyUseCase refuses; smbj
    // already brings bcprov-jdk18on, and the jdk15to18 flavour would clash.
    implementation(libs.pdfbox.android) {
        exclude(group = "org.bouncycastle")
    }
    // Play In-App Review (proprietary Play Core): Play build only. The fdroid
    // flavour ships a no-op ReviewLauncher (src/fdroid/).
    "playImplementation"(libs.play.review.ktx)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}

kover {
    reports {
        filters {
            excludes {
                // Generated code: Hilt/Dagger, KSP, Compose previews, R/BuildConfig.
                classes(
                    "*_Factory",
                    "*_Factory\$*",
                    "*_HiltModules*",
                    "*_MembersInjector",
                    "*_MembersInjector\$*",
                    "*_GeneratedInjector",
                    "*_Impl",
                    "*_Impl\$*",
                    "hilt_aggregated_deps.*",
                    "dagger.hilt.internal.aggregatedroot.codegen.*",
                    "com.filelens.commander.*ComposableSingletons*",
                    "*Preview*",
                    "*\$\$ExternalSyntheticLambda*",
                    "*.BuildConfig",
                    "*.R",
                    "*.R\$*"
                )
                packages(
                    "com.filelens.commander.ui.theme",
                    "com.filelens.commander.di",
                    "hilt_aggregated_deps",
                    "dagger.hilt.internal.aggregatedroot.codegen"
                )
                annotatedBy("androidx.compose.ui.tooling.preview.Preview")
            }
        }
        total {
            html { onCheck = false }
            xml { onCheck = false }
            verify {
                // Ratchet: current debug line coverage is ~4.97 %. Bump
                // this every time tests land. Run
                // `./gradlew :app:koverLogDebug` to see the live number.
                rule("Minimum line coverage") {
                    minBound(4)
                }
            }
        }
    }
}

tasks.named("check") {
    dependsOn("koverVerify")
}
