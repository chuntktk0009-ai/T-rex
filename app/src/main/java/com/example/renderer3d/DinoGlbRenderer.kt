package com.example.renderer3d

import android.content.Context
import android.opengl.Matrix
import android.view.Choreographer
import android.view.Surface
import android.view.TextureView
import com.example.data.DinoAnimationState
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer
import kotlin.math.abs

object FilamentRuntime {
    @Volatile
    private var initialized = false
    @Volatile
    var available: Boolean = true
        private set

    fun ensureInitialized(): Boolean {
        if (initialized) return available
        synchronized(this) {
            if (!initialized) {
                available = runCatching {
                    Utils.init()
                    true
                }.getOrDefault(false)
                initialized = true
            }
        }
        return available
    }
}

class DinoGlbRenderer(
    private val context: Context,
    private val isOverlayMode: Boolean = false
) {
    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var swapChain: SwapChain? = null
    private var uiHelper: UiHelper? = null

    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var filamentAsset: FilamentAsset? = null

    private var indirectLight: IndirectLight? = null
    private var sunLightEntity: Int = 0
    private var fillLightEntity: Int = 0
    private var cameraEntity: Int = 0

    private val animationNameToIndex = mutableMapOf<String, Int>()
    private var baseAnimationState: DinoAnimationState = DinoAnimationState.IDLE
    private var currentAnimationState: DinoAnimationState = DinoAnimationState.IDLE
    private var oneShotEndMs: Long = 0L
    private var animStartTimeNs: Long = 0L

    private var currentYawDeg: Float = 28f
    private var targetYawDeg: Float = 28f
    private val rootTransformMatrix = FloatArray(16)

    private var isStarted: Boolean = false
    private var isReleased: Boolean = false
    private var lastFrameRenderNs: Long = 0L

    private val choreographer: Choreographer by lazy { Choreographer.getInstance() }
    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isStarted || isReleased) return
            choreographer.postFrameCallback(this)

            val minIntervalNs = targetFrameIntervalNs()
            if (lastFrameRenderNs != 0L && (frameTimeNanos - lastFrameRenderNs) < minIntervalNs) {
                return
            }
            lastFrameRenderNs = frameTimeNanos
            renderFrame(frameTimeNanos)
        }
    }

    fun attachTo(textureView: TextureView): Boolean {
        if (isReleased) return false
        if (!FilamentRuntime.ensureInitialized()) return false

        return runCatching {
            textureView.isOpaque = false

            val eng = Engine.create()
            engine = eng
            renderer = eng.createRenderer().apply {
                clearOptions = clearOptions.apply {
                    clear = true
                    discard = false
                    clearColor = floatArrayOf(0f, 0f, 0f, 0f)
                }
            }
            scene = eng.createScene().apply {
                skybox = null
            }
            view = eng.createView().apply {
                scene = this@DinoGlbRenderer.scene
                blendMode = View.BlendMode.TRANSLUCENT
                isPostProcessingEnabled = !isOverlayMode
                antiAliasing = if (isOverlayMode) View.AntiAliasing.NONE else View.AntiAliasing.FXAA
                dynamicResolutionOptions = dynamicResolutionOptions.apply {
                    enabled = true
                    minScale = if (isOverlayMode) 0.7f else 0.85f
                    maxScale = 1.0f
                }
            }

            cameraEntity = EntityManager.get().create()
            camera = eng.createCamera(cameraEntity).apply {
                lookAt(
                    0.0, 0.72, 2.62,
                    0.0, 0.54, 0.0,
                    0.0, 1.0, 0.0
                )
            }
            view?.camera = camera

            setupLighting(eng, scene!!)
            loadGlbModel(eng, scene!!)

            uiHelper = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK).apply {
                isOpaque = false
                renderCallback = object : UiHelper.RendererCallback {
                    override fun onNativeWindowChanged(surface: Surface) {
                        val currentEng = engine ?: return
                        swapChain?.let { currentEng.destroySwapChain(it) }
                        swapChain = currentEng.createSwapChain(surface)
                    }

                    override fun onDetachedFromSurface() {
                        val currentEng = engine ?: return
                        swapChain?.let {
                            currentEng.destroySwapChain(it)
                            currentEng.flushAndWait()
                        }
                        swapChain = null
                    }

                    override fun onResized(width: Int, height: Int) {
                        val safeW = width.coerceAtLeast(1)
                        val safeH = height.coerceAtLeast(1)
                        view?.viewport = Viewport(0, 0, safeW, safeH)
                        camera?.setProjection(
                            38.0,
                            safeW.toDouble() / safeH.toDouble(),
                            0.1,
                            20.0,
                            Camera.Fov.VERTICAL
                        )
                    }
                }
                attachTo(textureView)
            }
            true
        }.getOrElse {
            release()
            false
        }
    }

    private fun setupLighting(eng: Engine, scn: Scene) {
        indirectLight = IndirectLight.Builder()
            .irradiance(1, floatArrayOf(0.92f, 0.95f, 0.90f))
            .intensity(40_000f)
            .build(eng)
        scn.indirectLight = indirectLight

        sunLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(1.0f, 0.98f, 0.93f)
            .intensity(95_000f)
            .direction(0.35f, -0.72f, -0.58f)
            .castShadows(false)
            .build(eng, sunLightEntity)
        scn.addEntity(sunLightEntity)

        fillLightEntity = EntityManager.get().create()
        LightManager.Builder(LightManager.Type.DIRECTIONAL)
            .color(0.84f, 0.95f, 1.0f)
            .intensity(38_000f)
            .direction(-0.55f, 0.35f, 0.70f)
            .castShadows(false)
            .build(eng, fillLightEntity)
        scn.addEntity(fillLightEntity)
    }

    private fun loadGlbModel(eng: Engine, scn: Scene) {
        val bytes = context.assets.open("dinosaur.glb").use { it.readBytes() }
        val buffer = ByteBuffer.wrap(bytes)

        val provider = UbershaderProvider(eng)
        materialProvider = provider
        val loader = AssetLoader(eng, provider, EntityManager.get())
        assetLoader = loader

        val asset = loader.createAsset(buffer) ?: return
        filamentAsset = asset

        val resLoader = ResourceLoader(eng)
        resourceLoader = resLoader
        resLoader.loadResources(asset)
        asset.releaseSourceData()

        scn.addEntities(asset.entities)

        val animator = asset.instance.animator
        animationNameToIndex.clear()
        for (i in 0 until animator.animationCount) {
            animationNameToIndex[animator.getAnimationName(i)] = i
        }
        animStartTimeNs = System.nanoTime()
        applyRootYawTransform(eng, asset)
    }

    fun setBaseAnimationState(state: DinoAnimationState) {
        baseAnimationState = state
        if (oneShotEndMs == 0L || System.currentTimeMillis() >= oneShotEndMs) {
            if (currentAnimationState != state) {
                switchAnimation(state)
            }
        }
    }

    fun playOneShot(state: DinoAnimationState, durationMs: Long = state.durationMs) {
        oneShotEndMs = System.currentTimeMillis() + durationMs
        switchAnimation(state)
    }

    fun addYawDelta(deltaDeg: Float) {
        targetYawDeg = (targetYawDeg + deltaDeg) % 360f
    }

    fun setTargetYaw(deg: Float) {
        targetYawDeg = deg % 360f
    }

    private fun switchAnimation(state: DinoAnimationState) {
        currentAnimationState = state
        animStartTimeNs = System.nanoTime()
        updateRenderQualityForState(state)
    }

    private fun updateRenderQualityForState(state: DinoAnimationState) {
        val v = view ?: return
        val active = state == DinoAnimationState.WALK ||
            state == DinoAnimationState.JUMP ||
            state == DinoAnimationState.HAPPY ||
            state == DinoAnimationState.EAT
        v.antiAliasing = when {
            isOverlayMode -> View.AntiAliasing.NONE
            active -> View.AntiAliasing.FXAA
            else -> View.AntiAliasing.NONE
        }
        v.dynamicResolutionOptions = v.dynamicResolutionOptions.apply {
            enabled = true
            minScale = when {
                state == DinoAnimationState.SLEEP -> 0.65f
                isOverlayMode && !active -> 0.72f
                else -> 0.88f
            }
            maxScale = 1.0f
        }
    }

    private fun targetFrameIntervalNs(): Long {
        return when (currentAnimationState) {
            DinoAnimationState.SLEEP -> 80_000_000L // ~12.5 FPS while sleeping to save battery
            DinoAnimationState.IDLE, DinoAnimationState.SAD -> if (isOverlayMode) 50_000_000L else 42_000_000L // ~20-24 FPS
            DinoAnimationState.WALK, DinoAnimationState.JUMP, DinoAnimationState.HAPPY, DinoAnimationState.EAT ->
                34_000_000L // ~29 FPS smooth action
        }
    }

    fun start() {
        if (isReleased || isStarted) return
        isStarted = true
        lastFrameRenderNs = 0L
        choreographer.postFrameCallback(frameCallback)
    }

    fun stop() {
        if (!isStarted) return
        isStarted = false
        choreographer.removeFrameCallback(frameCallback)
    }

    private fun renderFrame(frameTimeNanos: Long) {
        val eng = engine ?: return
        val rnd = renderer ?: return
        val vw = view ?: return
        val sc = swapChain ?: return
        val helper = uiHelper ?: return
        if (!helper.isReadyToRender) return

        // Check if one-shot animation completed
        if (oneShotEndMs > 0L && System.currentTimeMillis() >= oneShotEndMs) {
            oneShotEndMs = 0L
            if (currentAnimationState != baseAnimationState) {
                switchAnimation(baseAnimationState)
            }
        }

        val asset = filamentAsset
        if (asset != null) {
            val animator = asset.instance.animator
            val animIdx = animationNameToIndex[currentAnimationState.gltfName]
                ?: animationNameToIndex[DinoAnimationState.IDLE.gltfName]
                ?: 0
            if (animator.animationCount > 0) {
                val elapsedSec = ((frameTimeNanos - animStartTimeNs).coerceAtLeast(0L)) / 1_000_000_000f
                val duration = animator.getAnimationDuration(animIdx).coerceAtLeast(0.1f)
                val animTime = if (currentAnimationState.isLooping) {
                    elapsedSec % duration
                } else {
                    elapsedSec.coerceAtMost(duration)
                }
                animator.applyAnimation(animIdx, animTime)
                animator.updateBoneMatrices()
            }

            // Smooth yaw interpolation
            val diff = ((targetYawDeg - currentYawDeg + 540f) % 360f) - 180f
            if (abs(diff) > 0.1f) {
                currentYawDeg += diff * 0.22f
                applyRootYawTransform(eng, asset)
            }
        }

        if (rnd.beginFrame(sc, frameTimeNanos)) {
            rnd.render(vw)
            rnd.endFrame()
        }
    }

    private fun applyRootYawTransform(eng: Engine, asset: FilamentAsset) {
        Matrix.setIdentityM(rootTransformMatrix, 0)
        Matrix.rotateM(rootTransformMatrix, 0, currentYawDeg, 0f, 1f, 0f)
        val tm = eng.transformManager
        val instance = tm.getInstance(asset.root)
        if (instance != 0) {
            tm.setTransform(instance, rootTransformMatrix)
        }
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        stop()

        runCatching { uiHelper?.detach() }
        uiHelper = null

        val eng = engine
        if (eng != null) {
            runCatching {
                swapChain?.let { eng.destroySwapChain(it) }
                swapChain = null

                filamentAsset?.let { asset ->
                    scene?.removeEntities(asset.entities)
                    assetLoader?.destroyAsset(asset)
                }
                filamentAsset = null

                resourceLoader?.destroy()
                resourceLoader = null

                assetLoader?.destroy()
                assetLoader = null

                materialProvider?.destroyMaterials()
                materialProvider?.destroy()
                materialProvider = null

                indirectLight?.let { eng.destroyIndirectLight(it) }
                indirectLight = null

                if (sunLightEntity != 0) {
                    scene?.removeEntity(sunLightEntity)
                    eng.destroyEntity(sunLightEntity)
                    EntityManager.get().destroy(sunLightEntity)
                    sunLightEntity = 0
                }
                if (fillLightEntity != 0) {
                    scene?.removeEntity(fillLightEntity)
                    eng.destroyEntity(fillLightEntity)
                    EntityManager.get().destroy(fillLightEntity)
                    fillLightEntity = 0
                }

                view?.let { eng.destroyView(it) }
                view = null

                scene?.let { eng.destroyScene(it) }
                scene = null

                renderer?.let { eng.destroyRenderer(it) }
                renderer = null

                if (cameraEntity != 0) {
                    eng.destroyCameraComponent(cameraEntity)
                    EntityManager.get().destroy(cameraEntity)
                    cameraEntity = 0
                }
                camera = null

                eng.flushAndWait()
                eng.destroy()
            }
        }
        engine = null
    }
}
