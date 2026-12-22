plugins {
	alias(libs.plugins.android.dynamic.feature)
}

android {
	namespace = "com.coolApps.MultipleAlarmClock.feature.pushup"
	compileSdk {
		version = release(37) {
			minorApiLevel = 1
		}
	}

	defaultConfig {
		minSdk = 33
	}

	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_21
		targetCompatibility = JavaVersion.VERSION_21
	}
}

kotlin {
	compilerOptions {
		jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
	}
}

dependencies {
	implementation(project(":app"))
	implementation(libs.androidx.camera.core)
	implementation(libs.mlkit.pose.detection)
}
