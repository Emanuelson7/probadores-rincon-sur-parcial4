
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("jacoco") // Reporte de cobertura de pruebas unitarias
}

android {
    namespace = "com.duoc.probadores"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.duoc.probadores"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }

        debug {
            enableUnitTestCoverage = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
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
}

dependencies {
    // BOM de Compose
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")

    // UI Compose y Material Design 3
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // ViewModel y ciclo de vida
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")

    // Navegación
    implementation("androidx.navigation:navigation-compose:2.8.0")

    // Room
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Retrofit y Gson
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")

    // Pruebas unitarias
    testImplementation("junit:junit:4.13.2")
    testImplementation("io.mockk:mockk:1.13.12")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")

    // OkHttp: necesario para ResponseBody.toResponseBody() en las pruebas
    testImplementation("com.squareup.okhttp3:okhttp:4.12.0")
}

/*
 * Cobertura de la lógica de la aplicación:
 * ViewModels, repositorios y reglas de negocio.
 *
 * Ejecutar: ./gradlew jacocoLogicaReport
 * Resultado:
 * app/build/reports/jacoco/jacocoLogicaReport/html/index.html
 */

tasks.register<JacocoReport>("jacocoLogicaReport") {
    group = "verification"
    description = "Reporte de cobertura de ViewModels, repositorios y reglas de negocio"

    dependsOn("testDebugUnitTest")

    reports {
        html.required.set(true)
        xml.required.set(true)
    }

    val clasesLogica = fileTree("${layout.buildDirectory.get().asFile}/tmp/kotlin-classes/debug") {
        include(
            "**/domain/**",
            "**/data/repository/**",
            "**/ui/**/*ViewModel*.class",
            "**/util/Seguridad*.class",
            "**/util/UtilidadesKt*.class"
        )

        exclude(
            "**/ViewModelFactory*",
            "**/*ComposableSingletons*",
            "**/*\$\$*",
            "**/BuildConfig*"
        )
    }

    classDirectories.setFrom(clasesLogica)
    sourceDirectories.setFrom(files("src/main/java"))

    executionData.setFrom(
        fileTree(layout.buildDirectory.get().asFile) {
            include(
                "outputs/unit_test_code_coverage/debugUnitTest/*.exec",
                "jacoco/testDebugUnitTest.exec"
            )
        }
    )
}
