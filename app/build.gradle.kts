
import com.android.build.api.dsl.ApplicationExtension

plugins {
	alias(libs.plugins.android.application)
	alias(libs.plugins.ksp)
	alias(libs.plugins.kotlin.parcelize)
	alias(libs.plugins.posthog)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.baselineprofile)
	alias(libs.plugins.jetbrains.kotlin.serialization)
	alias(libs.plugins.protobuf)
	alias(libs.plugins.metro)
	alias(libs.plugins.detekt)
	alias(libs.plugins.room3)
	alias(libs.plugins.google.services)
}

val myAppName="Clock It"
configureAndroid()
fun Project.configureAndroid() {

    val revenueCatApiKey = System.getenv("REVENUECAT_API_KEY")
        ?: project.findProperty("REVENUECAT_API_KEY")?.toString()
        ?: "test_iTBvEbpLqrrFccKaYXPOWMgAYBI"

    val postHogApiKey = System.getenv("POSTHOG_API_KEY")
        ?: project.findProperty("POSTHOG_API_KEY")?.toString()
        ?: ""

    val skipPostHog = project.findProperty("skipPostHog")?.toString() == "true"
    val resolvedPostHogKey = if (skipPostHog) "" else postHogApiKey

    fun envOrProp(name: String, fallback: String): String =
        System.getenv(name)?.takeIf { it.isNotBlank() }
            ?: project.findProperty(name)?.toString()?.takeIf { it.isNotBlank() }
            ?: fallback

    val testAdmobAppId = "ca-app-pub-3940256099942544~3347511713"
    val testAdmobBannerId = "ca-app-pub-3940256099942544/6300978111"
    val testAdmobInterstitialId = "ca-app-pub-3940256099942544/1033173712"

    val admobAppId = envOrProp("ADMOB_APP_ID", testAdmobAppId)
    val admobBannerHomeId = envOrProp("ADMOB_BANNER_HOME_AD_UNIT_ID", testAdmobBannerId)
    val admobBannerAlarmId = envOrProp("ADMOB_BANNER_ALARM_AD_UNIT_ID", testAdmobBannerId)
    val admobBannerPickerId = envOrProp("ADMOB_BANNER_PICKER_AD_UNIT_ID", admobBannerHomeId)
    val admobBannerSoundListId = envOrProp("ADMOB_BANNER_SOUND_LIST_AD_UNIT_ID", admobBannerHomeId)
    val admobBannerMissionListId = envOrProp("ADMOB_BANNER_MISSION_LIST_AD_UNIT_ID", admobBannerHomeId)
    val admobBannerSettingsId = envOrProp("ADMOB_BANNER_SETTINGS_AD_UNIT_ID", admobBannerHomeId)
    val admobInterstitialSetAlarmId = envOrProp("ADMOB_INTERSTITIAL_SET_ALARM_AD_UNIT_ID", testAdmobInterstitialId)
    val admobInterstitialSoundSelectId = envOrProp("ADMOB_INTERSTITIAL_SOUND_SELECT_AD_UNIT_ID", admobInterstitialSetAlarmId)
    val admobInterstitialMissionSelectId = envOrProp("ADMOB_INTERSTITIAL_MISSION_SELECT_AD_UNIT_ID", admobInterstitialSetAlarmId)

    androidComponents {
        onVariants { variant ->
            val isRelease = variant.name == "release"
            fun putStringField(name: String, value: String) {
                variant.buildConfigFields?.put(
                    name,
                    com.android.build.api.variant.BuildConfigField("String", "\"$value\"", "")
                )
            }

            val resolvedAppId = if (isRelease) admobAppId else testAdmobAppId
            variant.manifestPlaceholders.put("admobAppId", resolvedAppId)
            putStringField("ADMOB_APP_ID", resolvedAppId)
            putStringField("ADMOB_BANNER_HOME_AD_UNIT_ID", if (isRelease) admobBannerHomeId else testAdmobBannerId)
            putStringField("ADMOB_BANNER_ALARM_AD_UNIT_ID", if (isRelease) admobBannerAlarmId else testAdmobBannerId)
            putStringField("ADMOB_BANNER_PICKER_AD_UNIT_ID", if (isRelease) admobBannerPickerId else testAdmobBannerId)
            putStringField("ADMOB_BANNER_SOUND_LIST_AD_UNIT_ID", if (isRelease) admobBannerSoundListId else testAdmobBannerId)
            putStringField("ADMOB_BANNER_MISSION_LIST_AD_UNIT_ID", if (isRelease) admobBannerMissionListId else testAdmobBannerId)
            putStringField("ADMOB_BANNER_SETTINGS_AD_UNIT_ID", if (isRelease) admobBannerSettingsId else testAdmobBannerId)
            putStringField("ADMOB_INTERSTITIAL_SET_ALARM_AD_UNIT_ID", if (isRelease) admobInterstitialSetAlarmId else testAdmobInterstitialId)
            putStringField("ADMOB_INTERSTITIAL_SOUND_SELECT_AD_UNIT_ID", if (isRelease) admobInterstitialSoundSelectId else testAdmobInterstitialId)
            putStringField("ADMOB_INTERSTITIAL_MISSION_SELECT_AD_UNIT_ID", if (isRelease) admobInterstitialMissionSelectId else testAdmobInterstitialId)
            putStringField("REVENUECAT_API_KEY", revenueCatApiKey)
            variant.buildConfigFields?.put(
                "SKIP_POSTHOG",
                com.android.build.api.variant.BuildConfigField("boolean", if (isRelease) skipPostHog.toString() else "true", "")
            )
            putStringField("POSTHOG_API_KEY", if (isRelease) resolvedPostHogKey else "")
            if (isRelease) {
                variant.packaging.resources.excludes.add("DebugProbesKt.bin")
            }
        }
    }

    extensions.configure<ApplicationExtension> {

        namespace = "com.coolApps.MultipleAlarmClock"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }

        defaultConfig {
            applicationId = "com.coolApps.MultipleAlarmClock"
            minSdk = 33
            targetSdk = 37
            versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
            versionName = project.findProperty("versionName") as String? ?: "1.0.0"
            testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            manifestPlaceholders["admobAppId"] = testAdmobAppId
            vectorDrawables {
                useSupportLibrary = true
            }
        }

		signingConfigs {
			create("release") {
				val keystoreFile = file("release.keystore")
				if (keystoreFile.exists()) {
					storeFile = keystoreFile
					storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
						?: project.findProperty("android.injected.signing.store.password")?.toString()
					keyAlias = System.getenv("ANDROID_KEY_ALIAS")
						?: project.findProperty("android.injected.signing.key.alias")?.toString()
					keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
						?: project.findProperty("android.injected.signing.key.password")?.toString()
				} else {
					// Local development - use debug keystore
					storeFile = file(System.getProperty("user.home") + "/.android/debug.keystore")
					storePassword = "android"
					keyAlias = "androiddebugkey"
					keyPassword = "android"
				}
			}
		}


		buildTypes {
            release {
                resValue("string", "app_name", myAppName)
                isShrinkResources = true
                isMinifyEnabled = true
                proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
                signingConfig = signingConfigs.getByName("release")
                ndk {
                    // Packs native debug symbols into the AAB so Play Console can symbolicate native crashes/ANRs
                    debugSymbolLevel = "FULL"
                }
            }
            debug {
				resValue("string", "app_name", myAppName)
            }
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }

        buildFeatures {
            compose = true
            buildConfig = true
            resValues = true
        }
        androidResources {
            localeFilters += listOf("en")
        }
        val enableAbiSplits = project.findProperty("enableAbiSplits")?.toString() == "true"
        if (enableAbiSplits) {
            splits {
                abi {
                    isEnable = true
                    reset()
                    include("arm64-v8a", "armeabi-v7a")
                    isUniversalApk = false
                }
            }
        } else {
            dynamicFeatures += setOf(":feature_pushup_mission")
        }
        packaging {
            if (enableAbiSplits) {
                jniLibs {
                    useLegacyPackaging = true
                }
                dex {
                    useLegacyPackaging = true
                }
            }
            resources {
                excludes += setOf(
                    "/META-INF/{AL2.0,LGPL2.1}",
                    "/META-INF/LICENSE*",
                    "/META-INF/NOTICE*",
                    "/META-INF/DEPENDENCIES",
                    "/META-INF/*.version",
                    "/META-INF/androidx/**",
                    "kotlin-tooling-metadata.json",
                    "**/*.proto",
                )
            }
        }
        testOptions {
            animationsDisabled = true
            managedDevices {
                localDevices {
                    create("pixel10") {
                        device = "Pixel 10"
                        apiLevel = 37
                        systemImageSource = "google"
                        testedAbi = "x86_64"
                    }
                }
            }
            unitTests {
                isIncludeAndroidResources = true
                // Add these for Robolectric
                all {
                    it.systemProperty("robolectric.logging", "stdout")
                    it.systemProperty("robolectric.graphicsMode", "NATIVE")
                    it.jvmArgs("-XX:+EnableDynamicAgentLoading", "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED")
                    it.testLogging {
                        events("passed", "skipped", "failed")
                        showStandardStreams = true
                        showExceptions = true
                        showStackTraces = true
                    }
                }

            }
        }
        lint {
            lintConfig = file("lint.xml")
            baseline = file("lint-baseline.xml")
            abortOnError = true
            checkReleaseBuilds = true
            explainIssues = true
        }
    }
}

detekt {
	buildUponDefaultConfig = true
	parallel = true
	config.setFrom(rootProject.file("config/detekt/detekt.yml"))
	baseline = rootProject.file("config/detekt/baseline.xml")
	basePath.set(rootDir)
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
	jvmTarget.set("21")
	baseline.set(rootProject.file("config/detekt/baseline.xml"))
	exclude("**/generated/**", "**/build/**")
	reports {
		checkstyle.required.set(true)
		html.required.set(true)
		sarif.required.set(true)
		markdown.required.set(true)
	}
}

tasks.withType<dev.detekt.gradle.DetektCreateBaselineTask>().configureEach {
	jvmTarget.set("21")
	baseline.set(rootProject.file("config/detekt/baseline.xml"))
	exclude("**/generated/**", "**/build/**")
}

tasks.matching { it.name == "detektDebug" || it.name == "detektBaselineDebug" }.configureEach {
	dependsOn("kspDebugKotlin", "generateDebugProto", "generateDebugBuildConfig")
}

tasks.matching { it.name == "detektRelease" || it.name == "detektBaselineRelease" }.configureEach {
	dependsOn("kspReleaseKotlin", "generateReleaseProto", "generateReleaseBuildConfig")
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
	dependsOn("detektDebug")
}

tasks.matching { it.name == "assembleRelease" || it.name == "bundleRelease" }.configureEach {
	dependsOn("detektRelease")
}

tasks.matching { it.name == "check" }.configureEach {
	dependsOn("detektDebug")
}

room3 {
	schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

protobuf {
	protoc {
		artifact = "com.google.protobuf:protoc:${libs.versions.googleProtobufKotlinLite.get()}"
	}
	generateProtoTasks {
		all().forEach { task ->
			task.builtins {
				create("java") {
					option("lite")
				}
				create("kotlin")
			}
		}
	}
}

dependencies {
	configurations.configureEach {
		exclude(group = "com.google.protobuf", module = "protobuf-lite")
		exclude(group = "com.google.android.gms", module = "play-services-ads")
		exclude(group = "com.google.android.gms", module = "play-services-ads-lite")
		exclude(group = "com.google.android.play", module = "core")
	}

	val composeBom = platform(libs.androidx.compose.bom)
	implementation(composeBom)
	androidTestImplementation(composeBom)
	implementation(platform(libs.firebase.bom))

	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.core.splashscreen)
	implementation(libs.androidx.lifecycle.runtime.ktx)
	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.work.runtime.ktx)
	implementation(libs.androidx.profileinstaller)

	implementation(libs.androidx.ui)
	implementation(libs.androidx.ui.graphics)
	implementation(libs.androidx.ui.text)
	implementation(libs.androidx.ui.tooling.preview)
	implementation(libs.androidx.compose.animation)
	implementation(libs.androidx.compose.animation.core)
	implementation(libs.androidx.compose.foundation)
	implementation(libs.androidx.compose.foundation.layout)
	implementation(libs.androidx.compose.material3)
	implementation(libs.androidx.compose.runtime)
	implementation(libs.androidx.compose.runtime.saveable)
	implementation(libs.androidx.material.icons.extended)

	implementation(libs.androidx.navigation3.runtime)
	implementation(libs.androidx.navigation3.ui)
	implementation(libs.androidx.lifecycle.viewmodel.navigation3)
	implementation(libs.androidx.compose.material3.adaptive)

	implementation(libs.metrox.android)
	implementation(libs.metrox.viewmodel.compose)
	implementation(libs.kotlinx.coroutines.android)
	implementation(libs.kotlinx.serialization.core)

	implementation(libs.androidx.room3.runtime)
	ksp(libs.androidx.room3.compiler)
	implementation(libs.androidx.appfunctions)
	ksp(libs.androidx.appfunctions.compiler)
	implementation(libs.androidx.datastore)
	implementation(libs.protobuf.kotlin.lite)

	implementation(libs.firebase.messaging)
	implementation(libs.play.services.appset)
	implementation(libs.ads.mobile.sdk)
	implementation(libs.mediation.facebook)
	implementation(libs.unity.ads)
	implementation(libs.mediation.unity)
	implementation(libs.purchases)
	implementation(libs.purchases.ui)
	implementation(libs.purchases.admob.next.gen)
	implementation(libs.review.ktx)
	implementation(libs.app.update.ktx)
	implementation(libs.accompanist.permissions)
	implementation(libs.posthog.android)
	implementation(libs.androidx.camera.core)
	implementation(libs.androidx.camera.camera2)
	implementation(libs.androidx.camera.lifecycle)
	implementation(libs.androidx.camera.compose)
	implementation(libs.play.services.mlkit.image.labeling)
	implementation(libs.play.feature.delivery.ktx)
	implementation(libs.mlkit.playstore.dynamic.feature.support)

	"baselineProfile"(project(":baselineprofile"))

	testImplementation(libs.junit)
	testImplementation(libs.androidx.junit.ktx)
	testImplementation(libs.kotlinx.coroutines.test)
	testImplementation(libs.robolectric)
	testImplementation(libs.mockk)
	testImplementation(libs.truth)

	androidTestImplementation(libs.androidx.junit.ktx)
	androidTestImplementation(libs.androidx.espresso.core)
	androidTestImplementation(libs.androidx.ui.test.junit4)
	androidTestImplementation(libs.kotlinx.coroutines.test)
	androidTestImplementation(libs.truth)

	debugImplementation(libs.androidx.ui.tooling)
	debugImplementation(libs.androidx.ui.test.manifest)

	detektPlugins(libs.compose.rules.detekt)
}
