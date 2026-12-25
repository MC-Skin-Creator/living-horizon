package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.ATIMeminfo;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GLCapabilities;
import org.lwjgl.opengl.NVXGPUMemoryInfo;
import oshi.hardware.GraphicsCard;
//? if >=26.4 {
/*import oshi.spi.SystemInfoFactory;
*///?} else
import oshi.SystemInfo;
//? if >=26.2 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.EXTMemoryBudget;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VkExtensionProperties;
import org.lwjgl.vulkan.VkPhysicalDevice;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryBudgetPropertiesEXT;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties;
import org.lwjgl.vulkan.VkPhysicalDeviceMemoryProperties2;
import org.lwjgl.vulkan.VkPhysicalDeviceProperties;

import java.nio.IntBuffer;
*///?}

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * Asks the driver how much video memory the graphics card has and how much of it is free
 * ({@link CardMemory}). OpenGL has no question of its own for it, only two extensions: NVIDIA's, which
 * Mesa answers too, and AMD's, which says what is free and not the total. Vulkan's memory budget says
 * both. The total alone is asked of the system otherwise, on a thread of its own: it may take a second.
 *
 * <p>Asked again once a second at most, and only while something shows it. On the render thread.
 */
public final class GraphicsMemory {
    private static final long KEPT_NANOS = 1_000_000_000L;
    /**
     * A processor's own graphics keep this much for themselves at most, and take the rest from the
     * system's memory: full there means nothing. Above it, a card with memory of its own.
     */
    private static final long OWN_MEMORY = 2L << 30;
    private static CardMemory last = CardMemory.UNKNOWN;
    private static long askedAt = System.nanoTime() - KEPT_NANOS;
    /** What the mod gives the images by itself is worked out again this often: the game's thread asks for it as it plays. */
    private static final long BUDGET_NANOS = 5_000_000_000L;
    private static CardMemory.@Nullable Budget automatic;
    private static long budgetAt;
    private static @Nullable Supplier<CardMemory> pretended;
    private static boolean failed;
    /** What the system says the card has, 0 while it does not say. */
    private static volatile long systemTotal;
    private static boolean systemAsked;
    //? if >=26.2 {
    /*private static @Nullable Boolean budgetTold;
    *///?}

    private GraphicsMemory() {
    }

    /** What the card has and what is free, a second old at most. */
    public static CardMemory read() {
        if (pretended != null) return pretended.get();
        long now = System.nanoTime();
        if (now - askedAt < KEPT_NANOS) return last;
        askedAt = now;
        if (failed) return last;
        try {
            last = ask();
        } catch (Exception | LinkageError e) {
            // Never worth a crash: the screens then say that the card does not tell.
            failed = true;
            last = CardMemory.UNKNOWN;
            LivingHorizonClient.LOGGER.warn("The graphics card's video memory could not be read", e);
        }
        return last;
    }

    /** What the simplified images may take with the settings as they are: the player's numbers, or the mod's. */
    public static CardMemory.Budget budget() {
        FarConfig config = FarConfig.get();
        return config.impostorMemoryAuto ? automatic() : new CardMemory.Budget(config.impostorMobMemory, config.impostorPlayerMemory);
    }

    /** What the mod gives them by itself on this card, whether or not the settings leave it to the mod. */
    public static CardMemory.Budget automatic() {
        long now = System.nanoTime();
        if (automatic != null && now - budgetAt < BUDGET_NANOS) return automatic;
        budgetAt = now;
        return automatic = read().automatic(ImpostorAtlas.loaded(false) + ImpostorAtlas.loaded(true)).settled(automatic);
    }

    /**
     * A look found no room, every image of the players or of the mobs being in use: when the settings leave
     * it to the mod and the card has room, they may take more from now on. Whether they may.
     */
    public static boolean grow(boolean players) {
        if (!FarConfig.get().impostorMemoryAuto) return false;
        CardMemory.Budget more = read().grown(automatic(), players, ImpostorAtlas.loaded(players));
        if (more != null) automatic = more;
        return more != null;
    }

    /** What the simplified images take of the card, and may take with the settings as they are. */
    public static CardMemory.Forecast forecast() {
        return forecast(settings());
    }

    /** The settings as they are, to be changed one by one. */
    public static PictureNeed.Settings settings() {
        return new PictureNeed.Settings(FarConfig.get(), automatic());
    }

    /** The same with other settings: for a value not kept yet. */
    public static CardMemory.Forecast forecast(PictureNeed.Settings settings) {
        ImpostorAtlas.VideoMemory memory = ImpostorAtlas.videoMemory();
        long pages = PictureNeed.bytes(ImpostorAtlas.met(), settings);
        return read().forecast(memory, settings.limit(false), settings.limit(true), LiveTiles.growth(settings.budget().mobs()))
                .chosenByTheMod(settings.automatic)
                .expecting(pages < 0 ? CardMemory.UNKNOWN_BYTES : pages + memory.previews() + memory.baking());
    }

    /** Answers {@code card} from now on, or the real one again with null: for the game tests. */
    public static void pretend(@Nullable CardMemory card) {
        pretendAsPlayed(card == null ? null : () -> card);
    }

    /** The same with a card asked again each time: one whose free memory follows what the images take. */
    public static void pretendAsPlayed(@Nullable Supplier<CardMemory> card) {
        pretended = card;
        automatic = null;
    }

    private static CardMemory ask() throws ReflectiveOperationException {
        if (DepthFar.openGl()) return openGl();
        //? if >=26.2 {
        /*return vulkan();
        *///?} else
        return CardMemory.UNKNOWN;
    }

    private static CardMemory openGl() {
        GLCapabilities caps = GL.getCapabilities();
        String renderer = GL11C.glGetString(GL11C.GL_RENDERER);
        if (CardMemory.drawsOnProcessor(renderer)) return CardMemory.UNKNOWN;
        long total = 0, free = -1, shared = 0, sharedFree = 0;
        if (caps.GL_NVX_gpu_memory_info) {
            total = kilobytes(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_DEDICATED_VIDMEM_NVX);
            free = kilobytes(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_CURRENT_AVAILABLE_VIDMEM_NVX);
            shared = Math.max(0, kilobytes(NVXGPUMemoryInfo.GL_GPU_MEMORY_INFO_TOTAL_AVAILABLE_MEMORY_NVX) - total);
        }
        if (caps.GL_ATI_meminfo) {
            // Free on the card, its largest block, free in the system's memory, its largest block.
            int[] texture = new int[4];
            GL11C.glGetIntegerv(ATIMeminfo.GL_TEXTURE_FREE_MEMORY_ATI, texture);
            if (free < 0) free = texture[0] * 1024L;
            sharedFree = texture[2] * 1024L;
        }
        if (total <= 0) total = systemTotal(renderer);
        // The system's answer is 32 bits wide with some drivers: 4 GB says no more than that there is as much.
        boolean cut = total >> 20 == 4095 || total == 1L << 32 && !caps.GL_NVX_gpu_memory_info;
        if (total <= OWN_MEMORY && free >= 0) {
            free += sharedFree;
            total = total <= 0 ? 0 : Math.max(total + shared, free);
        }
        return CardMemory.of(cut ? 0 : total, free);
    }

    private static long kilobytes(int question) {
        return GL11C.glGetInteger(question) * 1024L;
    }

    //? if >=26.2 {
    /*/^* The game's Vulkan device; throws when the game draws with something else. ^/
    public static VulkanDevice vulkanDevice() throws ReflectiveOperationException {
        Object front = RenderSystem.getDevice();
        java.lang.reflect.Field field = front.getClass().getDeclaredField("backend");
        field.setAccessible(true);
        if (!(field.get(front) instanceof VulkanDevice vulkan)) {
            throw new IllegalStateException("the game's device is neither OpenGL nor Vulkan");
        }
        return vulkan;
    }

    /^* Whether the card tells how much memory is free: asked of the card once, since it may be asked without the game having turned it on. ^/
    private static boolean tellsBudget(VkPhysicalDevice card) {
        if (budgetTold != null) return budgetTold;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer count = stack.mallocInt(1);
            VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, count, null);
            try (VkExtensionProperties.Buffer extensions = VkExtensionProperties.malloc(count.get(0))) {
                VK10.vkEnumerateDeviceExtensionProperties(card, (String) null, count, extensions);
                budgetTold = extensions.stream().anyMatch(e -> EXTMemoryBudget.VK_EXT_MEMORY_BUDGET_EXTENSION_NAME.equals(e.extensionNameString()));
            }
        }
        return budgetTold;
    }

    private static CardMemory vulkan() throws ReflectiveOperationException {
        VkPhysicalDevice card = vulkanDevice().vkDevice().getPhysicalDevice();
        boolean budget = tellsBudget(card);
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPhysicalDeviceProperties properties = VkPhysicalDeviceProperties.malloc(stack);
            VK10.vkGetPhysicalDeviceProperties(card, properties);
            boolean shares = properties.deviceType() == VK10.VK_PHYSICAL_DEVICE_TYPE_INTEGRATED_GPU
                    || properties.deviceType() == VK10.VK_PHYSICAL_DEVICE_TYPE_CPU;
            VkPhysicalDeviceMemoryBudgetPropertiesEXT budgets = VkPhysicalDeviceMemoryBudgetPropertiesEXT.calloc(stack).sType$Default();
            VkPhysicalDeviceMemoryProperties2 answer = VkPhysicalDeviceMemoryProperties2.calloc(stack).sType$Default();
            if (budget) answer.pNext(budgets.address());
            VK11.vkGetPhysicalDeviceMemoryProperties2(card, answer);
            VkPhysicalDeviceMemoryProperties memory = answer.memoryProperties();
            long total = 0, free = 0;
            for (int heap = 0; heap < memory.memoryHeapCount(); heap++) {
                long size = memory.memoryHeaps(heap).size();
                boolean own = (memory.memoryHeaps(heap).flags() & VK10.VK_MEMORY_HEAP_DEVICE_LOCAL_BIT) != 0;
                long left = budget ? Math.max(0, budgets.heapBudget(heap) - budgets.heapUsage(heap)) : 0;
                if (shares) {
                    // A processor's own graphics take from every heap.
                    total += size;
                    free += left;
                } else if (own && size > total) {
                    // The card's memory, not the small window onto it some drivers list beside.
                    total = size;
                    free = left;
                }
            }
            return CardMemory.of(total, budget ? free : -1);
        }
    }
    *///?}

    /** What the system says the card named {@code renderer} by OpenGL has, asked once on a thread of its own; 0 until it answers. */
    private static long systemTotal(@Nullable String renderer) {
        if (!systemAsked) {
            systemAsked = true;
            Thread thread = new Thread(() -> {
                try {
                    //? if >=26.4 {
                    /*systemTotal = total(SystemInfoFactory.create().getHardware().getGraphicsCards(), renderer);
                    *///?} else
                    systemTotal = total(new SystemInfo().getHardware().getGraphicsCards(), renderer);
                } catch (Exception | LinkageError e) {
                    LivingHorizonClient.LOGGER.info("The system does not say how much video memory the graphics card has: {}", e.toString());
                }
            }, "Living Horizon graphics card");
            thread.setDaemon(true);
            thread.start();
        }
        return systemTotal;
    }

    /** The memory of the card OpenGL draws with: the only one, or the one of that name; 0 when it cannot be told. */
    private static long total(List<GraphicsCard> cards, @Nullable String renderer) {
        if (cards.size() == 1) return cards.get(0).getVRam();
        String drawing = renderer == null ? "" : renderer.toLowerCase(Locale.ROOT);
        for (GraphicsCard card : cards) {
            String name = card.getName().toLowerCase(Locale.ROOT);
            if (!name.isBlank() && (drawing.contains(name) || !drawing.isEmpty() && name.contains(drawing))) return card.getVRam();
        }
        return 0;
    }
}
