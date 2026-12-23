package fr.clixmods.livinghorizon.render.impostor;

//? if >=26.2 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vulkan.VulkanDevice;
import com.mojang.blaze3d.vulkan.VulkanGpuTextureView;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.Shaderc;
import org.lwjgl.vulkan.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.LongBuffer;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.lwjgl.vulkan.VK10.*;

/^*
 * The picture thread when the game draws with Vulkan (from 26.2): the same job as
 * {@link BakeThread}'s OpenGL context, done with the game's own Vulkan device.
 *
 * <p>The views are recorded on a thread of their own into a command buffer of the mod's, with a
 * render pass, pipelines and images of the mod's: nothing of the game's is written. The game's
 * textures are only read, in the layout the game keeps them in ({@code GENERAL}), through views of
 * the mod's own ({@link #hold}): the game may close a texture while a figure waits here, and a
 * destroyed view written into a descriptor set may crash the driver. A Vulkan queue
 * takes one submitter at a time, so the recorded commands are handed to the game's thread, which
 * submits them as it draws ({@link #submitReady}); this thread then waits for them and reads the
 * pixels back. A figure one of whose textures was closed meanwhile is not submitted: it is asked for
 * again. Any failure turns the thread off for the session, as with OpenGL.
 ^/
final class VulkanBake {
    private VulkanBake() {
    }

    private static VkDevice device;
    private static VkQueue queue;
    private static int family;
    private static VkPhysicalDeviceMemoryProperties memory;

    /^* Recorded commands waiting for the game's thread to submit them. ^/
    private static final AtomicReference<Pending> READY = new AtomicReference<>();

    private record Pending(VkCommandBuffer commands, long fence, java.util.List<BakeThread.Held> held,
                           CountDownLatch submitted, boolean[] cancelled) {
    }

    /^* The game's Vulkan device, and the thread: on the game's thread. ^/
    static void start() throws ReflectiveOperationException {
        Object front = RenderSystem.getDevice();
        java.lang.reflect.Field field = front.getClass().getDeclaredField("backend");
        field.setAccessible(true);
        if (!(field.get(front) instanceof VulkanDevice vulkan)) {
            throw new IllegalStateException("the game's device is neither OpenGL nor Vulkan");
        }
        device = vulkan.vkDevice();
        queue = vulkan.graphicsQueue().vkQueue();
        family = vulkan.graphicsQueue().queueFamilyIndex();
        memory = VkPhysicalDeviceMemoryProperties.malloc();
        vkGetPhysicalDeviceMemoryProperties(device.getPhysicalDevice(), memory);
        Thread thread = new Thread(VulkanBake::run, "Living Horizon picture drawing (Vulkan)");
        thread.setDaemon(true);
        thread.start();
    }

    /^* The game's texture view of a texture, by its location; null for none. ^/
    static Object view(Identifier location) {
        // From 26.4 the texture manager hands out a texture's view and sampler alone.
        //? if >=26.4 {
        /^var texture = Minecraft.getInstance().getTextureManager().getTexture(location);
        return texture.textureView() instanceof VulkanGpuTextureView view ? view : null;
        ^///?} else {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location);
        return texture.getTextureView() instanceof VulkanGpuTextureView view ? view : null;
        //?}
    }

    /^*
     * A view of the mod's own on the texture of one of the game's, open: on the game's thread. The
     * game destroys a texture only once its last view is closed, and a closed view or texture only
     * once what was submitted before is drawn, so this one is good until it is released.
     ^/
    static BakeThread.Held hold(Object view) {
        VulkanGpuTextureView game = (VulkanGpuTextureView) view;
        VulkanGpuTextureView own = (VulkanGpuTextureView) RenderSystem.getDevice()
                .createTextureView(game.texture(), game.baseMipLevel(), game.mipLevels());
        return new BakeThread.Held(game, own.vkImageView(), own::close);
    }

    /^* On the game's thread, once a frame: submits what the thread recorded. ^/
    static void submitReady() {
        Pending pending = READY.getAndSet(null);
        if (pending == null) return;
        try {
            // Replaced since the figure was asked for: its picture would show the old texture.
            for (BakeThread.Held held : pending.held) {
                if (((VulkanGpuTextureView) held.view()).isClosed()) {
                    pending.cancelled[0] = true;
                    return;
                }
            }
            try (MemoryStack stack = MemoryStack.stackPush()) {
                VkSubmitInfo info = VkSubmitInfo.calloc(stack).sType$Default().pCommandBuffers(stack.pointers(pending.commands));
                check(vkQueueSubmit(queue, info, pending.fence), "submit");
            }
        } catch (Throwable e) {
            pending.cancelled[0] = true;
            BakeThread.off("submitting to Vulkan failed", e);
        } finally {
            pending.submitted.countDown();
        }
    }

    // --- On the thread -----------------------------------------------------------------------

    private static long renderPass, pipelineLayout, setLayout, sampler, pool, descriptors, fence;
    private static long vertexShader, fragmentShader;
    private static VkCommandBuffer commands;
    private static final long[] PIPELINES = new long[6];
    private static int width, height;
    private static long colour, colourMemory, colourView, depth, depthMemory, depthView, framebuffer;
    private static long readBuffer, readMemory, readBytes;
    private static long vertexBuffer, vertexMemory, vertexBytes;
    /^* Bytes of video memory the images and buffers above take, read on the render thread. ^/
    private static volatile long held;

    /^*
     * Bytes of video memory the thread holds: its colour and depth images, the size of the last
     * job, its read-back buffer and its vertex buffer, as asked for (the driver may round them up).
     ^/
    static long memory() {
        return held;
    }

    private static void note() {
        held = (long) width * height * 2 * 4 + readBytes + vertexBytes;
    }
    private static ByteBuffer readMapped, vertexMapped;

    /^* Image views at most a figure's pieces bind; more and the figure stays on the game's thread. ^/
    private static final int MAX_TEXTURES = 64;

    private static void run() {
        try {
            setUp();
        } catch (Throwable e) {
            BakeThread.off("the Vulkan thread could not be set up", e);
            fail();
            return;
        }
        while (true) {
            BakeThread.Job job;
            try {
                job = BakeThread.JOBS.take();
            } catch (InterruptedException e) {
                return;
            }
            try {
                draw(job);
            } catch (Throwable e) {
                BakeThread.off("drawing with Vulkan failed", e);
                BakeThread.finish(job, null, null);
                fail();
                return;
            }
        }
    }

    /^* Every figure still waiting is asked for again, and drawn on the game's thread. ^/
    private static void fail() {
        BakeThread.Job left;
        while ((left = BakeThread.JOBS.poll()) != null) BakeThread.finish(left, null, null);
    }

    private static final String VERTEX = """
            #version 450
            layout(location = 0) in vec3 Position;
            layout(location = 1) in vec2 UV0;
            layout(location = 2) in vec4 Color;
            layout(location = 3) in vec3 Normal;
            layout(push_constant) uniform Push {
                mat4 Projection;
                vec4 Light0;
                vec4 Light1;
                int Lit;
                float Cutout;
            } push;
            layout(location = 0) out vec2 uv;
            layout(location = 1) out vec4 colour;
            void main() {
                gl_Position = push.Projection * vec4(Position, 1.0);
                uv = UV0;
                // The game's minecraft_mix_light; none for what glows.
                float light = push.Lit == 0 ? 1.0
                        : min(1.0, (max(0.0, dot(push.Light0.xyz, Normal)) + max(0.0, dot(push.Light1.xyz, Normal))) * 0.6 + 0.4);
                colour = vec4(Color.rgb * light, Color.a);
            }
            """;

    private static final String FRAGMENT = """
            #version 450
            layout(set = 0, binding = 0) uniform sampler2D Sampler0;
            layout(push_constant) uniform Push {
                mat4 Projection;
                vec4 Light0;
                vec4 Light1;
                int Lit;
                float Cutout;
            } push;
            layout(location = 0) in vec2 uv;
            layout(location = 1) in vec4 colour;
            layout(location = 0) out vec4 fragColor;
            void main() {
                vec4 c = texture(Sampler0, uv) * colour;
                if (c.a < push.Cutout) discard;
                fragColor = c;
            }
            """;

    /^* Bytes of the push constants: the projection, the two lights, whether lit, the cut-out. ^/
    private static final int PUSH_BYTES = 104;

    private static void setUp() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkFormatProperties format = VkFormatProperties.calloc(stack);
            vkGetPhysicalDeviceFormatProperties(device.getPhysicalDevice(), VK_FORMAT_D32_SFLOAT, format);
            if ((format.optimalTilingFeatures() & VK_FORMAT_FEATURE_DEPTH_STENCIL_ATTACHMENT_BIT) == 0) {
                throw new IllegalStateException("no 32-bit float depth");
            }
            vertexShader = module(stack, VERTEX, Shaderc.shaderc_glsl_vertex_shader, "living horizon picture vertex");
            fragmentShader = module(stack, FRAGMENT, Shaderc.shaderc_glsl_fragment_shader, "living horizon picture fragment");

            // Colour and depth cleared, kept, then copied out: the dependencies make the game's earlier
            // writes to its textures visible, and the pictures visible to the copies.
            VkAttachmentDescription.Buffer attachments = VkAttachmentDescription.calloc(2, stack);
            attachments.get(0).format(VK_FORMAT_R8G8B8A8_UNORM).samples(VK_SAMPLE_COUNT_1_BIT)
                    .loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                    .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL);
            attachments.get(1).format(VK_FORMAT_D32_SFLOAT).samples(VK_SAMPLE_COUNT_1_BIT)
                    .loadOp(VK_ATTACHMENT_LOAD_OP_CLEAR).storeOp(VK_ATTACHMENT_STORE_OP_STORE)
                    .stencilLoadOp(VK_ATTACHMENT_LOAD_OP_DONT_CARE).stencilStoreOp(VK_ATTACHMENT_STORE_OP_DONT_CARE)
                    .initialLayout(VK_IMAGE_LAYOUT_UNDEFINED).finalLayout(VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL);
            VkAttachmentReference.Buffer colourRef = VkAttachmentReference.calloc(1, stack)
                    .attachment(0).layout(VK_IMAGE_LAYOUT_COLOR_ATTACHMENT_OPTIMAL);
            VkAttachmentReference depthRef = VkAttachmentReference.calloc(stack)
                    .attachment(1).layout(VK_IMAGE_LAYOUT_DEPTH_STENCIL_ATTACHMENT_OPTIMAL);
            VkSubpassDescription.Buffer subpass = VkSubpassDescription.calloc(1, stack)
                    .pipelineBindPoint(VK_PIPELINE_BIND_POINT_GRAPHICS).colorAttachmentCount(1)
                    .pColorAttachments(colourRef).pDepthStencilAttachment(depthRef);
            VkSubpassDependency.Buffer dependencies = VkSubpassDependency.calloc(2, stack);
            dependencies.get(0).srcSubpass(VK_SUBPASS_EXTERNAL).dstSubpass(0)
                    .srcStageMask(VK_PIPELINE_STAGE_ALL_COMMANDS_BIT).srcAccessMask(VK_ACCESS_MEMORY_WRITE_BIT)
                    .dstStageMask(VK_PIPELINE_STAGE_FRAGMENT_SHADER_BIT | VK_PIPELINE_STAGE_EARLY_FRAGMENT_TESTS_BIT
                            | VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT | VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT)
                    .dstAccessMask(VK_ACCESS_SHADER_READ_BIT | VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT
                            | VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_READ_BIT | VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT);
            dependencies.get(1).srcSubpass(0).dstSubpass(VK_SUBPASS_EXTERNAL)
                    .srcStageMask(VK_PIPELINE_STAGE_COLOR_ATTACHMENT_OUTPUT_BIT | VK_PIPELINE_STAGE_LATE_FRAGMENT_TESTS_BIT)
                    .srcAccessMask(VK_ACCESS_COLOR_ATTACHMENT_WRITE_BIT | VK_ACCESS_DEPTH_STENCIL_ATTACHMENT_WRITE_BIT)
                    .dstStageMask(VK_PIPELINE_STAGE_TRANSFER_BIT).dstAccessMask(VK_ACCESS_TRANSFER_READ_BIT);
            VkRenderPassCreateInfo pass = VkRenderPassCreateInfo.calloc(stack).sType$Default()
                    .pAttachments(attachments).pSubpasses(subpass).pDependencies(dependencies);
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateRenderPass(device, pass, null, handle), "render pass");
            renderPass = handle.get(0);

            VkDescriptorSetLayoutBinding.Buffer binding = VkDescriptorSetLayoutBinding.calloc(1, stack)
                    .binding(0).descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(1)
                    .stageFlags(VK_SHADER_STAGE_FRAGMENT_BIT);
            check(vkCreateDescriptorSetLayout(device, VkDescriptorSetLayoutCreateInfo.calloc(stack).sType$Default()
                    .pBindings(binding), null, handle), "descriptor layout");
            setLayout = handle.get(0);
            VkPushConstantRange.Buffer range = VkPushConstantRange.calloc(1, stack)
                    .stageFlags(VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT).offset(0).size(PUSH_BYTES);
            check(vkCreatePipelineLayout(device, VkPipelineLayoutCreateInfo.calloc(stack).sType$Default()
                    .pSetLayouts(stack.longs(setLayout)).pPushConstantRanges(range), null, handle), "pipeline layout");
            pipelineLayout = handle.get(0);

            // The pixels of the textures as they are, repeated.
            check(vkCreateSampler(device, VkSamplerCreateInfo.calloc(stack).sType$Default()
                    .magFilter(VK_FILTER_NEAREST).minFilter(VK_FILTER_NEAREST).mipmapMode(VK_SAMPLER_MIPMAP_MODE_NEAREST)
                    .addressModeU(VK_SAMPLER_ADDRESS_MODE_REPEAT).addressModeV(VK_SAMPLER_ADDRESS_MODE_REPEAT)
                    .addressModeW(VK_SAMPLER_ADDRESS_MODE_REPEAT).maxLod(0f), null, handle), "sampler");
            sampler = handle.get(0);

            VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(1, stack)
                    .type(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(MAX_TEXTURES);
            check(vkCreateDescriptorPool(device, VkDescriptorPoolCreateInfo.calloc(stack).sType$Default()
                    .maxSets(MAX_TEXTURES).pPoolSizes(sizes), null, handle), "descriptor pool");
            descriptors = handle.get(0);

            check(vkCreateCommandPool(device, VkCommandPoolCreateInfo.calloc(stack).sType$Default()
                    .flags(VK_COMMAND_POOL_CREATE_RESET_COMMAND_BUFFER_BIT).queueFamilyIndex(family), null, handle), "command pool");
            pool = handle.get(0);
            PointerBuffer buffer = stack.mallocPointer(1);
            check(vkAllocateCommandBuffers(device, VkCommandBufferAllocateInfo.calloc(stack).sType$Default()
                    .commandPool(pool).level(VK_COMMAND_BUFFER_LEVEL_PRIMARY).commandBufferCount(1), buffer), "command buffer");
            commands = new VkCommandBuffer(buffer.get(0), device);
            check(vkCreateFence(device, VkFenceCreateInfo.calloc(stack).sType$Default(), null, handle), "fence");
            fence = handle.get(0);
        }
    }

    private static long module(MemoryStack stack, String source, int kind, String name) {
        long compiler = Shaderc.shaderc_compiler_initialize();
        long options = Shaderc.shaderc_compile_options_initialize();
        long result = 0;
        try {
            Shaderc.shaderc_compile_options_set_target_env(options, Shaderc.shaderc_target_env_vulkan, Shaderc.shaderc_env_version_vulkan_1_0);
            result = Shaderc.shaderc_compile_into_spv(compiler, source, kind, name, "main", options);
            if (result == 0 || Shaderc.shaderc_result_get_compilation_status(result) != Shaderc.shaderc_compilation_status_success) {
                throw new IllegalStateException("compile " + name + ": "
                        + (result == 0 ? "no result" : Shaderc.shaderc_result_get_error_message(result)));
            }
            ByteBuffer code = Shaderc.shaderc_result_get_bytes(result);
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateShaderModule(device, VkShaderModuleCreateInfo.calloc(stack).sType$Default().pCode(code), null, handle), name);
            return handle.get(0);
        } finally {
            if (result != 0) Shaderc.shaderc_result_release(result);
            Shaderc.shaderc_compile_options_release(options);
            Shaderc.shaderc_compiler_release(compiler);
        }
    }

    /^* The pipeline for a way of blending, writing the depth or not: made once each. ^/
    private static long pipeline(BakeThread.Adapter adapter) {
        int key = adapter.blend().ordinal() * 2 + (adapter.depthWrite() ? 1 : 0);
        if (PIPELINES[key] != 0) return PIPELINES[key];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkPipelineShaderStageCreateInfo.Buffer stages = VkPipelineShaderStageCreateInfo.calloc(2, stack);
            stages.get(0).sType$Default().stage(VK_SHADER_STAGE_VERTEX_BIT).module(vertexShader).pName(stack.UTF8("main"));
            stages.get(1).sType$Default().stage(VK_SHADER_STAGE_FRAGMENT_BIT).module(fragmentShader).pName(stack.UTF8("main"));
            int stride = BakeThread.FLOATS * Float.BYTES;
            VkVertexInputBindingDescription.Buffer bindings = VkVertexInputBindingDescription.calloc(1, stack)
                    .binding(0).stride(stride).inputRate(VK_VERTEX_INPUT_RATE_VERTEX);
            VkVertexInputAttributeDescription.Buffer attributes = VkVertexInputAttributeDescription.calloc(4, stack);
            attributes.get(0).location(0).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(0);
            attributes.get(1).location(1).binding(0).format(VK_FORMAT_R32G32_SFLOAT).offset(3 * Float.BYTES);
            attributes.get(2).location(2).binding(0).format(VK_FORMAT_R32G32B32A32_SFLOAT).offset(5 * Float.BYTES);
            attributes.get(3).location(3).binding(0).format(VK_FORMAT_R32G32B32_SFLOAT).offset(9 * Float.BYTES);
            VkPipelineColorBlendAttachmentState.Buffer blend = VkPipelineColorBlendAttachmentState.calloc(1, stack)
                    .colorWriteMask(VK_COLOR_COMPONENT_R_BIT | VK_COLOR_COMPONENT_G_BIT | VK_COLOR_COMPONENT_B_BIT | VK_COLOR_COMPONENT_A_BIT);
            switch (adapter.blend()) {
                case NONE -> blend.blendEnable(false);
                case ALPHA -> blend.blendEnable(true)
                        .srcColorBlendFactor(VK_BLEND_FACTOR_SRC_ALPHA).dstColorBlendFactor(VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                        .colorBlendOp(VK_BLEND_OP_ADD)
                        .srcAlphaBlendFactor(VK_BLEND_FACTOR_ONE).dstAlphaBlendFactor(VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA)
                        .alphaBlendOp(VK_BLEND_OP_ADD);
                // Added to the figure's colour, never to the empty pixels round it.
                case ADDITIVE -> blend.blendEnable(true)
                        .srcColorBlendFactor(VK_BLEND_FACTOR_ONE).dstColorBlendFactor(VK_BLEND_FACTOR_ONE)
                        .colorBlendOp(VK_BLEND_OP_ADD)
                        .srcAlphaBlendFactor(VK_BLEND_FACTOR_ZERO).dstAlphaBlendFactor(VK_BLEND_FACTOR_ONE)
                        .alphaBlendOp(VK_BLEND_OP_ADD);
            }
            VkGraphicsPipelineCreateInfo.Buffer info = VkGraphicsPipelineCreateInfo.calloc(1, stack).sType$Default()
                    .pStages(stages)
                    .pVertexInputState(VkPipelineVertexInputStateCreateInfo.calloc(stack).sType$Default()
                            .pVertexBindingDescriptions(bindings).pVertexAttributeDescriptions(attributes))
                    .pInputAssemblyState(VkPipelineInputAssemblyStateCreateInfo.calloc(stack).sType$Default()
                            .topology(VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST))
                    .pViewportState(VkPipelineViewportStateCreateInfo.calloc(stack).sType$Default().viewportCount(1).scissorCount(1))
                    .pRasterizationState(VkPipelineRasterizationStateCreateInfo.calloc(stack).sType$Default()
                            .polygonMode(VK_POLYGON_MODE_FILL).cullMode(VK_CULL_MODE_NONE)
                            .frontFace(VK_FRONT_FACE_COUNTER_CLOCKWISE).lineWidth(1f))
                    .pMultisampleState(VkPipelineMultisampleStateCreateInfo.calloc(stack).sType$Default()
                            .rasterizationSamples(VK_SAMPLE_COUNT_1_BIT))
                    .pDepthStencilState(VkPipelineDepthStencilStateCreateInfo.calloc(stack).sType$Default()
                            .depthTestEnable(true).depthWriteEnable(adapter.depthWrite()).depthCompareOp(VK_COMPARE_OP_LESS_OR_EQUAL))
                    .pColorBlendState(VkPipelineColorBlendStateCreateInfo.calloc(stack).sType$Default().pAttachments(blend))
                    .pDynamicState(VkPipelineDynamicStateCreateInfo.calloc(stack).sType$Default()
                            .pDynamicStates(stack.ints(VK_DYNAMIC_STATE_VIEWPORT, VK_DYNAMIC_STATE_SCISSOR)))
                    .layout(pipelineLayout).renderPass(renderPass).subpass(0);
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateGraphicsPipelines(device, VK_NULL_HANDLE, info, null, handle), "pipeline");
            return PIPELINES[key] = handle.get(0);
        }
    }

    /^* A memory type with the given properties among those a resource may use, with the {@code better} ones too if any has them. ^/
    private static int memoryType(int allowed, int properties, int better) {
        int[] types = new int[memory.memoryTypeCount()];
        for (int i = 0; i < types.length; i++) types[i] = memory.memoryTypes(i).propertyFlags();
        int type = BakeThread.memoryType(types, allowed, properties, better);
        if (type < 0) throw new IllegalStateException("no memory type with " + Integer.toHexString(properties));
        return type;
    }

    /^*
     * A buffer the CPU writes or reads, mapped for good: its handle and memory. One it reads is asked for
     * in cached memory: a graphics card's first type is often not, and reading 8 MB of pictures back
     * from it took a tenth of a second.
     ^/
    private static long[] hostBuffer(long bytes, int usage, boolean read) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateBuffer(device, VkBufferCreateInfo.calloc(stack).sType$Default().size(bytes).usage(usage)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE), null, handle), "buffer");
            long buffer = handle.get(0);
            VkMemoryRequirements needs = VkMemoryRequirements.calloc(stack);
            vkGetBufferMemoryRequirements(device, buffer, needs);
            int type = memoryType(needs.memoryTypeBits(), VK_MEMORY_PROPERTY_HOST_VISIBLE_BIT | VK_MEMORY_PROPERTY_HOST_COHERENT_BIT,
                    read ? VK_MEMORY_PROPERTY_HOST_CACHED_BIT : 0);
            check(vkAllocateMemory(device, VkMemoryAllocateInfo.calloc(stack).sType$Default().allocationSize(needs.size())
                    .memoryTypeIndex(type), null, handle), "buffer memory");
            long memory = handle.get(0);
            check(vkBindBufferMemory(device, buffer, memory, 0), "bind buffer");
            return new long[]{buffer, memory};
        }
    }

    private static ByteBuffer map(long memory, long bytes) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer at = stack.mallocPointer(1);
            check(vkMapMemory(device, memory, 0, bytes, 0, at), "map");
            return MemoryUtil.memByteBuffer(at.get(0), (int) bytes).order(ByteOrder.nativeOrder());
        }
    }

    private static void freeBuffer(long buffer, long memory) {
        if (buffer == 0) return;
        vkUnmapMemory(device, memory);
        vkDestroyBuffer(device, buffer, null);
        vkFreeMemory(device, memory, null);
    }

    /^* An image only the GPU uses: its handle, memory and view. ^/
    private static long[] image(int format, int usage, int aspect, int w, int h) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateImage(device, VkImageCreateInfo.calloc(stack).sType$Default().imageType(VK_IMAGE_TYPE_2D)
                    .format(format).extent(e -> e.width(w).height(h).depth(1)).mipLevels(1).arrayLayers(1)
                    .samples(VK_SAMPLE_COUNT_1_BIT).tiling(VK_IMAGE_TILING_OPTIMAL).usage(usage)
                    .sharingMode(VK_SHARING_MODE_EXCLUSIVE).initialLayout(VK_IMAGE_LAYOUT_UNDEFINED), null, handle), "image");
            long image = handle.get(0);
            VkMemoryRequirements needs = VkMemoryRequirements.calloc(stack);
            vkGetImageMemoryRequirements(device, image, needs);
            int type = memoryType(needs.memoryTypeBits(), VK_MEMORY_PROPERTY_DEVICE_LOCAL_BIT, 0);
            check(vkAllocateMemory(device, VkMemoryAllocateInfo.calloc(stack).sType$Default().allocationSize(needs.size())
                    .memoryTypeIndex(type), null, handle), "image memory");
            long memory = handle.get(0);
            check(vkBindImageMemory(device, image, memory, 0), "bind image");
            check(vkCreateImageView(device, VkImageViewCreateInfo.calloc(stack).sType$Default().image(image)
                    .viewType(VK_IMAGE_VIEW_TYPE_2D).format(format)
                    .subresourceRange(r -> r.aspectMask(aspect).baseMipLevel(0).levelCount(1).baseArrayLayer(0).layerCount(1)),
                    null, handle), "image view");
            return new long[]{image, memory, handle.get(0)};
        }
    }

    /^* The colour and depth images, their framebuffer and the buffer they are read into, as large as a job. ^/
    private static void target(int w, int h) {
        if (w == width && h == height) return;
        if (framebuffer != 0) {
            vkDestroyFramebuffer(device, framebuffer, null);
            vkDestroyImageView(device, colourView, null);
            vkDestroyImage(device, colour, null);
            vkFreeMemory(device, colourMemory, null);
            vkDestroyImageView(device, depthView, null);
            vkDestroyImage(device, depth, null);
            vkFreeMemory(device, depthMemory, null);
            freeBuffer(readBuffer, readMemory);
        }
        long[] c = image(VK_FORMAT_R8G8B8A8_UNORM, VK_IMAGE_USAGE_COLOR_ATTACHMENT_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT,
                VK_IMAGE_ASPECT_COLOR_BIT, w, h);
        colour = c[0];
        colourMemory = c[1];
        colourView = c[2];
        long[] d = image(VK_FORMAT_D32_SFLOAT, VK_IMAGE_USAGE_DEPTH_STENCIL_ATTACHMENT_BIT | VK_IMAGE_USAGE_TRANSFER_SRC_BIT,
                VK_IMAGE_ASPECT_DEPTH_BIT, w, h);
        depth = d[0];
        depthMemory = d[1];
        depthView = d[2];
        try (MemoryStack stack = MemoryStack.stackPush()) {
            LongBuffer handle = stack.mallocLong(1);
            check(vkCreateFramebuffer(device, VkFramebufferCreateInfo.calloc(stack).sType$Default().renderPass(renderPass)
                    .pAttachments(stack.longs(colourView, depthView)).width(w).height(h).layers(1), null, handle), "framebuffer");
            framebuffer = handle.get(0);
        }
        // The colour, then the depth: 4 bytes a pixel each.
        readBytes = (long) w * h * 8;
        long[] read = hostBuffer(readBytes, VK_BUFFER_USAGE_TRANSFER_DST_BIT, true);
        readBuffer = read[0];
        readMemory = read[1];
        readMapped = map(readMemory, readBytes);
        width = w;
        height = h;
        note();
    }

    /^* The vertex buffer, grown to hold at least {@code bytes}. ^/
    private static void vertices(long bytes) {
        if (bytes <= vertexBytes) return;
        freeBuffer(vertexBuffer, vertexMemory);
        long size = Math.max(bytes, Math.max(1 << 20, vertexBytes * 2));
        long[] made = hostBuffer(size, VK_BUFFER_USAGE_VERTEX_BUFFER_BIT, false);
        vertexBuffer = made[0];
        vertexMemory = made[1];
        vertexMapped = map(vertexMemory, size);
        vertexBytes = size;
        note();
    }

    private static void draw(BakeThread.Job job) throws InterruptedException {
        int w = job.width(), h = job.height(), render = job.render(), views = job.moves().length;
        target(w, h);

        // Every piece's triangles, one after the other in the vertex buffer.
        int pieces = job.pieces().size();
        FloatBuffer[] data = new FloatBuffer[pieces];
        long total = 0;
        try {
            for (int i = 0; i < pieces; i++) {
                data[i] = BakeThread.vertices(job.pieces().get(i), job);
                total += (long) data[i].remaining() * Float.BYTES;
            }
            vertices(total);
            FloatBuffer out = vertexMapped.clear().asFloatBuffer();
            for (FloatBuffer piece : data) out.put(piece);
        } finally {
            for (FloatBuffer piece : data) if (piece != null) MemoryUtil.memFree(piece);
        }
        long[] offsets = new long[pieces];
        int[] counts = new int[pieces];
        {
            long at = 0;
            for (int i = 0; i < pieces; i++) {
                offsets[i] = at;
                counts[i] = job.pieces().get(i).mesh().count / 4 * 6 * views;
                at += (long) counts[i] * BakeThread.FLOATS * Float.BYTES;
            }
        }

        try (MemoryStack stack = MemoryStack.stackPush()) {
            // One descriptor set per texture.
            check(vkResetDescriptorPool(device, descriptors, 0), "reset descriptors");
            Map<Long, Long> sets = new HashMap<>();
            for (BakeThread.Piece piece : job.pieces()) {
                if (sets.containsKey(piece.texture())) continue;
                if (sets.size() == MAX_TEXTURES) throw new IllegalStateException("more than " + MAX_TEXTURES + " textures");
                LongBuffer set = stack.mallocLong(1);
                check(vkAllocateDescriptorSets(device, VkDescriptorSetAllocateInfo.calloc(stack).sType$Default()
                        .descriptorPool(descriptors).pSetLayouts(stack.longs(setLayout)), set), "descriptor set");
                VkDescriptorImageInfo.Buffer image = VkDescriptorImageInfo.calloc(1, stack)
                        .sampler(sampler).imageView(piece.texture()).imageLayout(VK_IMAGE_LAYOUT_GENERAL);
                VkWriteDescriptorSet.Buffer write = VkWriteDescriptorSet.calloc(1, stack).sType$Default()
                        .dstSet(set.get(0)).dstBinding(0).descriptorCount(1)
                        .descriptorType(VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).pImageInfo(image);
                vkUpdateDescriptorSets(device, write, null);
                sets.put(piece.texture(), set.get(0));
            }

            check(vkResetCommandBuffer(commands, 0), "reset commands");
            check(vkBeginCommandBuffer(commands, VkCommandBufferBeginInfo.calloc(stack).sType$Default()
                    .flags(VK_COMMAND_BUFFER_USAGE_ONE_TIME_SUBMIT_BIT)), "begin");
            VkClearValue.Buffer clear = VkClearValue.calloc(2, stack);
            // The colour cleared to nothing, as calloc leaves it.
            clear.get(1).depthStencil().depth(1f).stencil(0);
            vkCmdBeginRenderPass(commands, VkRenderPassBeginInfo.calloc(stack).sType$Default().renderPass(renderPass)
                    .framebuffer(framebuffer).renderArea(a -> a.offset(o -> o.set(0, 0)).extent(e -> e.set(w, h)))
                    .pClearValues(clear), VK_SUBPASS_CONTENTS_INLINE);
            vkCmdSetViewport(commands, 0, VkViewport.calloc(1, stack).x(0f).y(0f).width(w).height(h).minDepth(0f).maxDepth(1f));
            vkCmdSetScissor(commands, 0, VkRect2D.calloc(1, stack).offset(o -> o.set(0, 0)).extent(e -> e.set(w, h)));
            vkCmdBindVertexBuffers(commands, 0, stack.longs(vertexBuffer), stack.longs(0L));
            // The OpenGL thread's projection, its depth from 0 to 1: rows and depths come back the same.
            ByteBuffer push = stack.malloc(PUSH_BYTES);
            new Matrix4f().setOrtho(0f, w, h, 0f, -1000f, 1000f, true).get(0, push);
            push.putFloat(64, job.light0().x).putFloat(68, job.light0().y).putFloat(72, job.light0().z).putFloat(76, 0f);
            push.putFloat(80, job.light1().x).putFloat(84, job.light1().y).putFloat(88, job.light1().z).putFloat(92, 0f);
            long bound = -1;
            for (int i = 0; i < pieces; i++) {
                BakeThread.Piece piece = job.pieces().get(i);
                long pipeline = pipeline(piece.adapter());
                if (pipeline != bound) {
                    vkCmdBindPipeline(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, pipeline);
                    bound = pipeline;
                }
                push.putInt(96, piece.adapter().lit() ? 1 : 0).putFloat(100, piece.adapter().cutout());
                vkCmdPushConstants(commands, pipelineLayout, VK_SHADER_STAGE_VERTEX_BIT | VK_SHADER_STAGE_FRAGMENT_BIT, 0, push);
                vkCmdBindDescriptorSets(commands, VK_PIPELINE_BIND_POINT_GRAPHICS, pipelineLayout, 0,
                        stack.longs(sets.get(piece.texture())), null);
                vkCmdDraw(commands, counts[i], 1, (int) (offsets[i] / ((long) BakeThread.FLOATS * Float.BYTES)), 0);
            }
            vkCmdEndRenderPass(commands);
            VkBufferImageCopy.Buffer copy = VkBufferImageCopy.calloc(1, stack).bufferOffset(0)
                    .imageSubresource(r -> r.aspectMask(VK_IMAGE_ASPECT_COLOR_BIT).mipLevel(0).baseArrayLayer(0).layerCount(1))
                    .imageExtent(e -> e.width(w).height(h).depth(1));
            vkCmdCopyImageToBuffer(commands, colour, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, readBuffer, copy);
            if (job.depth()) {
                copy.bufferOffset((long) w * h * 4)
                        .imageSubresource(r -> r.aspectMask(VK_IMAGE_ASPECT_DEPTH_BIT).mipLevel(0).baseArrayLayer(0).layerCount(1));
                vkCmdCopyImageToBuffer(commands, depth, VK_IMAGE_LAYOUT_TRANSFER_SRC_OPTIMAL, readBuffer, copy);
            }
            VkBufferMemoryBarrier.Buffer toHost = VkBufferMemoryBarrier.calloc(1, stack).sType$Default()
                    .srcAccessMask(VK_ACCESS_TRANSFER_WRITE_BIT).dstAccessMask(VK_ACCESS_HOST_READ_BIT)
                    .srcQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED).dstQueueFamilyIndex(VK_QUEUE_FAMILY_IGNORED)
                    .buffer(readBuffer).offset(0).size(VK_WHOLE_SIZE);
            vkCmdPipelineBarrier(commands, VK_PIPELINE_STAGE_TRANSFER_BIT, VK_PIPELINE_STAGE_HOST_BIT, 0, null, toHost, null);
            check(vkEndCommandBuffer(commands), "end");
            check(vkResetFences(device, fence), "reset fence");

            // Handed to the game's thread, which submits it as it draws its frame.
            boolean[] cancelled = {false};
            CountDownLatch submitted = new CountDownLatch(1);
            READY.set(new Pending(commands, fence, job.held(), submitted, cancelled));
            submitted.await();
            if (cancelled[0]) {
                BakeThread.finish(job, null, null);
                return;
            }
            int result;
            while ((result = vkWaitForFences(device, stack.longs(fence), true, 1_000_000_000L)) == VK_TIMEOUT) {
                // A second at most each time: a lost device answers otherwise.
            }
            check(result, "wait");
        }

        IntBuffer pixels = readMapped.clear().asIntBuffer();
        FloatBuffer depths = job.depth() ? readMapped.position(w * h * 4).slice().order(ByteOrder.nativeOrder()).asFloatBuffer() : null;
        readMapped.clear();
        int[][] pictures = new int[views][];
        float[][] heights = depths == null ? null : new float[job.views()][];
        for (int view = 0; view < views; view++) {
            int left = view % job.columns() * render, bottom = h - (view / job.columns() + 1) * render;
            int[] picture = pictures[view] = new int[render * render];
            for (int row = 0; row < render; row++) pixels.get((bottom + row) * w + left, picture, row * render, render);
            if (heights != null && view < job.views()) {
                float[] cell = new float[render * render];
                for (int row = 0; row < render; row++) depths.get((bottom + row) * w + left, cell, row * render, render);
                heights[view] = ImpostorPixels.heights(cell, false);
            }
        }
        BakeThread.finish(job, pictures, heights);
    }

    private static void check(int result, String what) {
        if (result != VK_SUCCESS) throw new IllegalStateException(what + ": VkResult " + result);
    }
}
*///?}
