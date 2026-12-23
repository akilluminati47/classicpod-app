package com.akilluminati47.upod;

/**
 * The generations a player can be dressed as. Sizes are fractions of the body's width, measured from photos;
 * the screen's height follows from its resolution.
 */
final class PodStyle {
    // Kinds of screen.
    static final int MONO = 0;
    static final int COLOR = 1;
    static final int SPLIT = 2;
    static final int TALL = 3;
    static final int TOUCH = 4;
    // Kinds of controls.
    static final int CLICK = 0;
    static final int RING = 1;
    static final int BUTTONS = 2;
    static final int HOME = 3;
    static final int NONE = 4;
    static final int PAD = 5;
    // Kinds of body.
    static final int GLOSS = 0;
    static final int METAL = 1;
    static final int CURVED = 2;
    static final int CLIP = 3;

    /** One colour a generation was sold in. On touch models "wheel" is the front around the screen. */
    static final class Finish {
        final String name;
        final int body;
        final int wheel;
        final int label;
        final int button;

        Finish(String name, int body, int wheel, int label, int button) {
            this.name = name;
            this.body = 0xFF000000 | body;
            this.wheel = 0xFF000000 | wheel;
            this.label = 0xFF000000 | label;
            this.button = 0xFF000000 | button;
        }
    }

    final String id;
    final String name;
    final int kind;
    final int controls;
    final int shell;
    final int vw;
    final int vh;
    float ratio;
    float corner;
    float screenW;
    float screenTop;
    float frame;
    float wheelY;
    float wheelD;
    float buttonD;
    int rows;
    int head;
    int paper;
    int ink;
    Finish[] finishes;

    private PodStyle(String id, String name, int kind, int controls, int shell, int vw, int vh) {
        this.id = id;
        this.name = name;
        this.kind = kind;
        this.controls = controls;
        this.shell = shell;
        this.vw = vw;
        this.vh = vh;
    }

    private PodStyle body(double ratio, double corner) {
        this.ratio = (float) ratio;
        this.corner = (float) corner;
        return this;
    }

    private PodStyle screen(double width, double top, double frame) {
        this.screenW = (float) width;
        this.screenTop = (float) top;
        this.frame = (float) frame;
        return this;
    }

    private PodStyle wheel(double y, double size, double button) {
        this.wheelY = (float) y;
        this.wheelD = (float) size;
        this.buttonD = (float) button;
        return this;
    }

    private PodStyle list(int head, int rows, int paper, int ink) {
        this.head = head;
        this.rows = rows;
        this.paper = 0xFF000000 | paper;
        this.ink = 0xFF000000 | ink;
        return this;
    }

    private PodStyle in(Finish... finishes) {
        this.finishes = finishes;
        return this;
    }

    private static Finish f(String name, int body, int wheel, int label, int button) {
        return new Finish(name, body, wheel, label, button);
    }

    /** Aluminium with a white wheel and a centre button in the body's colour. */
    private static Finish alu(String name, int body) {
        return f(name, body, 0xF1F2F3, 0x8E9196, body);
    }

    /** Small touch models: coloured metal around a white or black front. */
    private static Finish touch(String name, int body, int front, int ring) {
        return f(name, body, front, ring, front);
    }

    /** The clip-on model: its colour falls evenly from the top edge to the bottom one, and the ring is white or black. */
    private static Finish clip(String name, int top, int bottom, boolean blackRing) {
        return f(name, top, blackRing ? 0x0B0D0F : 0xF9FBFE, blackRing ? 0xE4E7EA : 0xA2AAB0, bottom);
    }

    static final PodStyle[] ALL = {
        new PodStyle("1g", "Original (2001)", MONO, RING, GLOSS, 160, 128)
            .body(1.69, 0.065).screen(0.69, 0.10, 0.012).wheel(1.18, 0.857, 0.237).list(19, 6, 0xC6D0BF, 0x2C3830)
            .in(f("White", 0xF3F3F0, 0xEFEFEC, 0x8C8C8A, 0xF1F1EE)),
        new PodStyle("3g", "3rd Gen (2003)", MONO, BUTTONS, GLOSS, 160, 128)
            .body(1.69, 0.09).screen(0.67, 0.10, 0.012).wheel(1.26, 0.646, 0.247).list(19, 6, 0xC4DCFB, 0x46578C)
            .in(f("White", 0xF2F2F1, 0xE9E9E8, 0xE8503A, 0xF0F0EF)),
        new PodStyle("mini", "Mini (2004)", MONO, CLICK, CURVED, 138, 110)
            .body(1.8, 0.10).screen(0.66, 0.13, 0.014).wheel(1.28, 0.764, 0.26).list(17, 6, 0xCBDDEA, 0x323E57)
            .in(f("Silver", 0xC3C6CA, 0xE9EAEB, 0x8B9096, 0xC9CCD0), f("Blue", 0x6FA9C8, 0xE9EAEB, 0x5E9ABB, 0x79B0CD),
                f("Pink", 0xD79AB4, 0xE9EAEB, 0xCB83A2, 0xDCA5BC), f("Green", 0xA9C46C, 0xE9EAEB, 0x92B04E, 0xB2CB7A),
                f("Gold", 0xCDB980, 0xE9EAEB, 0xB7A05C, 0xD3C18D)),
        new PodStyle("4g", "4th Gen (2004)", MONO, CLICK, GLOSS, 160, 128)
            .body(1.70, 0.09).screen(0.67, 0.10, 0.012).wheel(1.18, 0.68, 0.25).list(19, 6, 0xDFE1F1, 0x38335A)
            .in(f("White", 0xF4F4F3, 0xC9CCD3, 0xFFFFFF, 0xF2F2F1)),
        new PodStyle("photo", "Photo (2004)", COLOR, CLICK, GLOSS, 220, 176)
            .body(1.70, 0.09).screen(0.67, 0.10, 0.014).wheel(1.18, 0.68, 0.25).list(22, 8, 0xFFFFFF, 0x101216)
            .in(f("White", 0xF4F4F3, 0xC9CCD3, 0xFFFFFF, 0xF2F2F1)),
        new PodStyle("nano1", "Nano 1 (2005)", COLOR, CLICK, GLOSS, 176, 132)
            .body(2.25, 0.085).screen(0.76, 0.105, 0.028).wheel(1.56, 0.72, 0.27).list(20, 6, 0xFFFFFF, 0x101216)
            .in(f("Black", 0x151517, 0x2A2A2D, 0xE9E9EA, 0x151517), f("White", 0xF4F4F3, 0xCDD0D6, 0xFFFFFF, 0xF2F2F1)),
        new PodStyle("video", "Video (2005)", COLOR, CLICK, GLOSS, 320, 240)
            .body(1.675, 0.085).screen(0.82, 0.085, 0.025).wheel(1.2, 0.63, 0.225).list(24, 9, 0xFFFFFF, 0x101216)
            .in(f("White", 0xF4F4F3, 0xD2D5DA, 0xFFFFFF, 0xF2F2F1), f("Black", 0x141416, 0x2B2B2E, 0xE9E9EA, 0x141416)),
        new PodStyle("nano2", "Nano 2 (2006)", COLOR, CLICK, CURVED, 176, 132)
            .body(2.25, 0.12).screen(0.76, 0.115, 0.022).wheel(1.56, 0.72, 0.27).list(20, 6, 0xFFFFFF, 0x101216)
            .in(alu("Silver", 0xC6C9CD), alu("Blue", 0x3F9CCB), alu("Green", 0x7DB843), alu("Pink", 0xE0609A),
                f("Black", 0x1E1E20, 0x111113, 0xE4E4E6, 0x242427), alu("Red", 0xC5202F)),
        new PodStyle("classic", "Classic (2007)", SPLIT, CLICK, METAL, 320, 240)
            .body(1.675, 0.075).screen(0.82, 0.085, 0.025).wheel(1.2, 0.63, 0.235).list(20, 10, 0xFFFFFF, 0x101216)
            .in(f("Silver", 0xC4C7CB, 0xF3F4F5, 0x8E9196, 0xC4C7CB), f("Black", 0x3C3D40, 0x141416, 0xE9E9EA, 0x5A5B5F)),
        new PodStyle("nano3", "Nano 3 (2007)", SPLIT, CLICK, METAL, 320, 240)
            .body(1.335, 0.10).screen(0.78, 0.07, 0.035).wheel(0.985, 0.54, 0.25).list(20, 10, 0xFFFFFF, 0x101216)
            .in(alu("Silver", 0xC6C9CD), alu("Blue", 0x8FC3D3), alu("Green", 0xA9D3AE),
                f("Black", 0x2B2B2E, 0x141416, 0xE4E4E6, 0x3A3A3E), alu("Red", 0xB01F30)),
        new PodStyle("nano4", "Nano 4 (2008)", TALL, CLICK, CURVED, 240, 320)
            .body(2.3, 0.075).screen(0.79, 0.09, 0.035).wheel(1.72, 0.74, 0.29).list(20, 11, 0xFFFFFF, 0x101216)
            .in(alu("Silver", 0xC6C9CD), f("Black", 0x2F3033, 0x141416, 0xE4E4E6, 0x38393D), alu("Purple", 0x6F4AA3),
                alu("Blue", 0x1E86C8), alu("Green", 0x86BE2C), alu("Yellow", 0xF0CC1E), alu("Orange", 0xEE7A22),
                alu("Pink", 0xE0458C), alu("Red", 0xBE1E2D)),
        new PodStyle("nano5", "Nano 5 (2009)", TALL, CLICK, CURVED, 240, 376)
            .body(2.36, 0.07).screen(0.79, 0.08, 0.04).wheel(1.87, 0.71, 0.34).list(20, 11, 0xFFFFFF, 0x101216)
            .in(alu("Purple", 0x5B2FA8), alu("Silver", 0xC9CCD0), f("Black", 0x232326, 0x101012, 0xE4E4E6, 0x2C2C30),
                alu("Blue", 0x0F73C4), alu("Green", 0x3FA535), alu("Yellow", 0xF2C70F), alu("Orange", 0xF07A12),
                alu("Pink", 0xE8488F), alu("Red", 0xB5121F)),
        new PodStyle("nano6", "Nano 6 (2010)", TOUCH, NONE, METAL, 240, 240)
            .body(0.917, 0.085).screen(0.74, 0.0885, 0.065).list(38, 5, 0xFFFFFF, 0x101216)
            .in(touch("Silver", 0xCDD0D4, 0x0B0B0C, 0), touch("Graphite", 0x55575B, 0x0B0B0C, 0), touch("Blue", 0x3E8FC4, 0x0B0B0C, 0),
                touch("Green", 0x86B94A, 0x0B0B0C, 0), touch("Orange", 0xE58A3C, 0x0B0B0C, 0), touch("Pink", 0xE0689C, 0x0B0B0C, 0),
                touch("Red", 0xC32333, 0x0B0B0C, 0)),
        new PodStyle("nano7", "Nano 7 (2012)", TOUCH, HOME, METAL, 240, 432)
            .body(1.93, 0.13).screen(0.80, 0.17, 0.0).wheel(1.77, 0.19, 0.0).list(44, 9, 0xFFFFFF, 0x101216)
            .in(touch("Silver", 0xD0D3D7, 0xF4F4F5, 0xB9BCC1), touch("Slate", 0x4A4C51, 0x0E0E10, 0x4A4C51),
                touch("Blue", 0x3FA2D6, 0xF4F4F5, 0xB9BCC1), touch("Green", 0x8CC63E, 0xF4F4F5, 0xB9BCC1),
                touch("Yellow", 0xF2D33C, 0xF4F4F5, 0xB9BCC1), touch("Pink", 0xEE6C8C, 0xF4F4F5, 0xB9BCC1),
                touch("Purple", 0x8A6BB5, 0xF4F4F5, 0xB9BCC1), touch("Red", 0xD0243A, 0xF4F4F5, 0xB9BCC1)),
        // 31.6 mm wide and 29 mm tall. It has no screen, so the sizes of one are only there to be filled in.
        new PodStyle("shuffle", "Shuffle (2010)", COLOR, PAD, CLIP, 220, 152)
            .body(0.918, 0.012).screen(0.1, 0.0, 0.0).wheel(0.459, 0.792, 0.472).list(20, 6, 0xFFFFFF, 0x101216)
            .in(clip("Blue", 0x66A2D9, 0x2D66A9, false), clip("Silver", 0xC1C2C7, 0x95979C, true), clip("Green", 0x9BBD4F, 0x72932A, false),
                clip("Orange", 0xE99F28, 0xC17616, false), clip("Pink", 0xE66D9F, 0xC93377, false), clip("Purple", 0xD394CE, 0xA86FA4, false),
                clip("Yellow", 0xDDDB4C, 0xC1BF3D, false), clip("Slate", 0x434D59, 0x242B34, true), clip("Red", 0xDA3C48, 0xA61421, false)),
    };

    static PodStyle byId(String id) {
        for (PodStyle style : ALL) {
            if (style.id.equals(id)) {
                return style;
            }
        }
        return null;
    }
}
