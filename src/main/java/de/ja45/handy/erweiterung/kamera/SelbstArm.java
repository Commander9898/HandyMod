package de.ja45.handy.erweiterung.kamera;

import de.ja45.handy.erweiterung.hand.HandHalter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

/**
 * Überall, wo man sich selbst sieht, hält der eigene Arm das Handy: Im Selfie und im Videoanruf streckt er sich zur
 * Kamera (das Handy ist die Kamera), in der F5-Ansicht hält er ein kleines Handy vor dem Körper.
 */
public final class SelbstArm {
    /** Hand im Selfie, von der Kamera aus gesehen (Blöcke): nach unten und nach vorn. */
    private static final float HAND_UNTEN = 0.36f;
    private static final float HAND_VOR = 0.34f;

    private static boolean welt;
    private static Matrix4f modell;

    private static SelfiePose.Drehung letzte;
    private static long letztesF5;

    private SelbstArm() {
    }

    /** Nur beim Zeichnen der Welt, nicht für die Figur im Inventar. */
    public static void weltBeginn() {
        welt = true;
        modell = null;
    }

    public static void weltEnde() {
        welt = false;
        modell = null;
    }

    /** Selfie-Bild: Arm streckt sich zur Kamera. */
    private static boolean selfie() {
        return welt && KameraLive.selfieBild();
    }

    /** F5-Ansicht mit offenem Handy. */
    public static boolean f5() {
        return welt && !KameraLive.selfieBild() && !Minecraft.getInstance().options.getCameraType().isFirstPerson()
                && HandHalter.haeltHandy(SelfieWinkel.links());
    }

    private static boolean ich(int id) {
        var p = Minecraft.getInstance().player;
        return p != null && p.getId() == id;
    }

    /** Hält die eigene Figur in diesem Bild ein sichtbares Handy? */
    public static boolean handyInHand(AvatarRenderState s) {
        return ich(s.id) && f5();
    }

    /** Die Handy-Hand hält kein Item (wie in der Ich-Perspektive). */
    public static void zustand(AvatarRenderState s) {
        if (!ich(s.id) || !selfie() && !f5()) {
            return;
        }
        if (SelfieWinkel.links()) {
            s.leftHandItemState.clear();
            s.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        } else {
            s.rightHandItemState.clear();
            s.rightArmPose = HumanoidModel.ArmPose.EMPTY;
        }
    }

    /** Lage der eigenen Figur merken, kurz bevor sie gezeichnet wird. */
    public static void lage(Object s, Matrix4fc pose) {
        if (s instanceof AvatarRenderState a && ich(a.id) && selfie()) {
            modell = new Matrix4f(pose);
        }
    }

    /** Nach der normalen Animation – gilt auch für die Rüstung, die dieselbe Haltung bekommt. */
    public static void haltung(HumanoidModel<?> m, HumanoidRenderState s) {
        if (!welt || !(s instanceof AvatarRenderState a) || !ich(a.id)) {
            return;
        }
        boolean links = SelfieWinkel.links();
        ModelPart arm = links ? m.leftArm : m.rightArm;
        if (selfie() && modell != null) {
            var kamera = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
            // schmales Bild (Anruf, Messenger): Hand weiter zur Mitte, sonst verschwindet der Arm am Rand
            float seite = Math.max(0.09f, Math.min(0.20f, 0.09f + (KameraLive.verhaeltnis() - 0.5f) * 0.6f));
            // Der Spieler schaut in die Kamera: seine linke Hand ist im Bild rechts
            Vector3f hand = SelfiePose.vonKamera(modell, kamera, links ? seite : -seite, -HAND_UNTEN, HAND_VOR);
            SelfiePose.Drehung d = SelfiePose.arm(new Vector3f(arm.x, arm.y, arm.z), hand);
            arm.setRotation(d.x(), d.y(), 0);
            arm.yScale = d.dehnung();
            letzte = d;
            Vector3f linse = SelfiePose.vonKamera(modell, kamera, 0, 0, 0);
            SelfiePose.Drehung k = SelfiePose.kopf(new Vector3f(m.head.x, m.head.y - 4, m.head.z), linse);
            m.head.setRotation(k.x(), k.y(), 0);
        } else if (f5() && s.swimAmount <= 0 && !s.isFallFlying) {
            letztesF5 = System.currentTimeMillis();
            // Unterarm vor der Brust, folgt ein wenig dem Blick
            float neigung = Math.max(-0.5f, Math.min(0.5f, m.head.xRot * 0.6f));
            arm.setRotation(-1.2f + neigung, (links ? 0.38f : -0.38f) + m.head.yRot * 0.4f, 0);
        }
    }

    /** Für Tests: letzte Armhaltung im Selfie. */
    public static SelfiePose.Drehung testHaltung() {
        return letzte;
    }

    /** Für Tests: hielt die Figur in der F5-Ansicht gerade das Handy? */
    public static boolean testF5() {
        return System.currentTimeMillis() - letztesF5 < 400;
    }
}
