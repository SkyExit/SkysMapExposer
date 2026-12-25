import java.lang.instrument.*;
import java.security.ProtectionDomain;
import org.objectweb.asm.*;
import static org.objectweb.asm.Opcodes.*;

public class HiddenClient implements ClassFileTransformer {
    public static void premain(String args, Instrumentation inst) {
        inst.addTransformer(new HiddenClient());
        System.setProperty("log4j2.configurationFile", System.getProperty("log4j.configurationFile"));
    }
    public byte[] transform(ClassLoader loader, String name, Class<?> original, ProtectionDomain domain, byte[] bytes) {
        boolean sdl = name.equals("org/lwjgl/sdl/SDLVideo") || name.equals("org/lwjgl/sdl/SDLMouse");
        boolean window = name.equals("com/mojang/blaze3d/platform/Window");
        boolean game = name.equals("net/minecraft/client/Minecraft");
        if (!(sdl || window || game)) return null;
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(ASM9, writer) {
            public MethodVisitor visitMethod(int access, String method, String desc, String sig, String[] errors) {
                MethodVisitor out = super.visitMethod(access, method, desc, sig, errors);
                if (sdl && (method.equals("SDL_ShowWindow") || method.equals("SDL_RaiseWindow") || method.equals("SDL_SetWindowMouseGrab") ||
                            method.equals("SDL_SetWindowRelativeMouseMode") || method.equals("SDL_WarpMouseInWindow") || method.equals("SDL_HideCursor") ||
                            method.equals("SDL_ShowCursor")) || window && method.equals("isFocused")) {
                    out.visitCode();
                    if (desc.endsWith("Z")) {
                        out.visitInsn(ICONST_1);
                        out.visitInsn(IRETURN);
                    } else if (desc.endsWith("V")) out.visitInsn(RETURN);
                    else throw new IllegalStateException(desc);
                    out.visitMaxs(1, 0);
                    out.visitEnd();
                    return null;
                }
                if (window && method.equals("createWindow") || game && method.equals("runTick")) {
                    return new MethodVisitor(ASM9, out) {
                        public void visitCode() {
                            super.visitCode();
                            if (game) {
                                super.visitMethodInsn(INVOKESTATIC, "FrameClock", "frame", "()V", false);
                            }
                        }
                        public void visitLdcInsn(Object value) {
                            super.visitLdcInsn(window && Long.valueOf(8224).equals(value) ? 8232L : value);
                        }
                    };
                }
                return out;
            }
        }, 0);
        return writer.toByteArray();
    }
}