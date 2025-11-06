
plugins {
    id("com.android.application")
    
}

android {
    namespace = "com.aa.arduinocarcontrol"
    compileSdk = 35
    
    
    defaultConfig {
        applicationId = "com.aa.arduinocarcontrol"
        minSdk = 29
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        
        vectorDrawables { 
            useSupportLibrary = true
        }
        
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    
    buildFeatures {
        viewBinding = true
    }
    
}

dependencies {
    implementation("com.github.Stirven0:crash-handler:0.0.3")
    implementation("com.github.Stirven0:game-controls:0.0.6"){
        isChanging = true
    }
    
    implementation("androidx.navigation:navigation-ui:2.5.3")
    implementation("androidx.constraintlayout:constraintlayout:2.2.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.navigation:navigation-fragment:2.5.3")
    implementation("androidx.appcompat:appcompat:1.7.1")
    
    val camerax_version = "1.3.0"
    implementation("androidx.camera:camera-core:${camerax_version}")
    implementation("androidx.camera:camera-camera2:${camerax_version}")
    implementation("androidx.camera:camera-lifecycle:${camerax_version}")
    implementation("androidx.camera:camera-view:${camerax_version}")
    
    implementation("androidx.lifecycle:lifecycle-livedata:2.6.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.6.2")
    
    // Para el servidor HTTP
    implementation("com.koushikdutta.async:androidasync:3.1.0")
    
    // Para procesamiento de imágenes
    implementation("androidx.media3:media3-common:1.1.1")
}