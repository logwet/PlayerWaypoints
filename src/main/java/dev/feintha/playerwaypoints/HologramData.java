package dev.feintha.playerwaypoints;

import eu.pb4.polymer.virtualentity.api.elements.AbstractElement;
import eu.pb4.polymer.virtualentity.api.elements.DisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.MarkerElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import eu.pb4.polymer.virtualentity.api.tracker.EntityTrackedData;
import net.minecraft.world.entity.Display;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.MustBeInvokedByOverriders;

import java.time.Instant;
import java.util.Optional;

public abstract class HologramData<T, E extends AbstractElement> {
    HologramData(T data) {
        this.data = data;
        this.element = createElement();
    }
    T data;
    E element;
    public abstract E createElement();

    public E getElement() { return element; }

    public T getData() { return data; }
    public void setData(T data) { this.data = data; }

    public abstract void updateElement();
    public Vec3 getPosition(Vec3 origin, int line) {
        return origin.relative(Direction.UP, (line * 0.25f));
    }
    public static abstract class DisplayHologramData<T, E extends DisplayElement> extends HologramData<T, E>{
        public Display.BillboardConstraints billboardMode = Display.BillboardConstraints.VERTICAL;
        public float shadowRadius = 0;
        public float shadowStrength = 1;
        DisplayHologramData(T data) {
            super(data);
        }

        @Override @MustBeInvokedByOverriders
        public void updateElement() {
            element.setBillboardMode(billboardMode);
            element.setShadowRadius(shadowRadius);
            element.setShadowStrength(shadowStrength);
        }
    }
    public static class TextDisplayHologramData extends DisplayHologramData<Component, TextDisplayElement> {
        TextDisplayHologramData(Component data) { super(data==null? Component.empty():data); }
        public boolean seeThrough;
        public int backgroundColor = 1073741824; // 0,0,0,0.25
        public Display.TextDisplay.Align textAlignment = Display.TextDisplay.Align.CENTER;
        public boolean shadow;
        public int lineWidth = Integer.MAX_VALUE;
        @Override
        public TextDisplayElement createElement() {
            return (element = new TextDisplayElement(data));
        }

        @Override
        public void updateElement() {
            super.updateElement();
            element.setText(data);
            element.setLineWidth(lineWidth);
            element.setShadow(shadow);
            element.setTextAlignment(textAlignment);
            element.setBackground(backgroundColor);
            element.setSeeThrough(seeThrough);
        }
    }
    public static class MarkerHologramData extends HologramData<Component, MarkerElement> {
        MarkerHologramData(Component data) { super(data); }

        @Override
        public MarkerElement createElement() {
            element = new MarkerElement();
            element.getDataTracker().set(EntityTrackedData.CUSTOM_NAME, Optional.ofNullable(data));
            element.getDataTracker().set(EntityTrackedData.NAME_VISIBLE, true);
            element.setInvisible(true);
            return element;
        }

        @Override
        public Vec3 getPosition(Vec3 origin, int line) {
            return super.getPosition(origin, line).relative(Direction.DOWN, 0.25f);
        }

        @Override
        public void updateElement() {
            element.getDataTracker().set(EntityTrackedData.CUSTOM_NAME, Optional.ofNullable(data));
            element.getDataTracker().set(EntityTrackedData.NAME_VISIBLE, true);
            element.setInvisible(true);

        }
    }
}