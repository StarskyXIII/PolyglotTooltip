package com.starskyxiii.polyglottooltip.legacy.mixin.jei;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.starskyxiii.polyglottooltip.legacy.integration.jei.HeiSecondaryIndex;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.JeiSearch;
import com.starskyxiii.polyglottooltip.legacy.integration.jei.SearchIndex;

import mezz.jei.gui.ingredients.IIngredientListElement;
import mezz.jei.search.GeneralizedSuffixTree;
import mezz.jei.search.IElementSearch;
import mezz.jei.search.PrefixInfo;
import net.minecraft.util.NonNullList;

@Pseudo
@Mixin(targets = "mezz.jei.ingredients.IngredientFilter", remap = false)
public abstract class HeiFilterMixin implements SearchIndex {
    @Shadow private IElementSearch elementSearch;

    @Unique private int polyglot$generation;
    @Unique private IElementSearch polyglot$search;
    @Unique private HeiSecondaryIndex polyglot$target;
    @Unique private List<Object> polyglot$elements;
    @Unique private int polyglot$indexed;
    @Unique private GeneralizedSuffixTree<Object> polyglot$tokens;
    @Unique private boolean polyglot$refreshing;
    @Unique private boolean polyglot$hasSnapshot;

    @Shadow
    public abstract void invalidateCache();

    @Shadow
    private void notifyListenersOfChange() {}

    @ModifyArg(method = {"<init>", "modesChanged"}, at = @At(value = "INVOKE",
            target = "Lmezz/jei/search/IElementSearch;addAll(Lnet/minecraft/util/NonNullList;)V"))
    private NonNullList<IIngredientListElement> polyglot$captureElements(NonNullList<IIngredientListElement> elements) {
        polyglot$elements = new ArrayList<>(elements);
        return elements;
    }

    @Inject(method = "<init>", at = @At("RETURN"))
    private void polyglot$track(CallbackInfo ci) {
        polyglot$generation = JeiSearch.track(this);
        polyglot$reset(false);
    }

    @Inject(method = "addIngredients", at = @At("RETURN"))
    private void polyglot$added(NonNullList<IIngredientListElement> elements, CallbackInfo ci) {
        polyglot$elements.addAll(elements);
    }

    @Inject(method = "addIngredient", at = @At("RETURN"))
    private void polyglot$added(IIngredientListElement<?> element, CallbackInfo ci) {
        polyglot$elements.add(element);
    }

    @Inject(method = "modesChanged", at = @At("RETURN"))
    void polyglot$searchChanged(CallbackInfo ci) {
        if (elementSearch != polyglot$search) {
            polyglot$reset(false);
        }
    }

    @Inject(method = "getIngredientListUncached", at = @At("HEAD"))
    private void polyglot$beforeSearch(String filterText, CallbackInfoReturnable<List<?>> cir) {
        if (polyglot$needsIndex(filterText)) {
            JeiSearch.indexBeforeSearch(this);
        }
    }

    @Unique
    boolean polyglot$needsIndex(String filterText) {
        return polyglot$tokens != null && !filterText.isEmpty() && (!polyglot$refreshing || !polyglot$hasSnapshot);
    }

    @Override
    public int polyglot$generation() {
        return polyglot$generation;
    }

    @Override
    public void polyglot$indexPending(long budgetNanos) {
        if (polyglot$tokens == null) {
            return;
        }
        if (polyglot$indexed < polyglot$elements.size()) {
            polyglot$indexed = JeiSearch.indexElements(polyglot$elements, polyglot$indexed, budgetNanos, polyglot$tokens::put);
        }
        if (polyglot$indexed >= polyglot$elements.size()) {
            polyglot$hasSnapshot = polyglot$indexed > 0;
            if (polyglot$refreshing) {
                polyglot$refreshing = false;
                polyglot$target.polyglot$setTokens(polyglot$tokens);
                invalidateCache();
                notifyListenersOfChange();
            }
        }
    }

    @Override
    public void polyglot$rebuild() {
        polyglot$generation = JeiSearch.track(this);
        polyglot$reset(true);
        if (!polyglot$refreshing) {
            invalidateCache();
            notifyListenersOfChange();
        }
    }

    @Unique
    private void polyglot$reset(boolean refresh) {
        if (!refresh || elementSearch != polyglot$search) {
            polyglot$hasSnapshot = false;
        }
        polyglot$search = elementSearch;
        polyglot$indexed = 0;
        polyglot$target = polyglot$findTarget(elementSearch);
        if (polyglot$elements == null) {
            polyglot$elements = polyglot$target == null ? new ArrayList<>() : new ArrayList<>(elementSearch.getAllIngredients());
        }
        polyglot$tokens = polyglot$target == null ? null : new GeneralizedSuffixTree<>();
        polyglot$refreshing = refresh && polyglot$tokens != null && !polyglot$elements.isEmpty();
        if (polyglot$tokens != null && !polyglot$refreshing) {
            polyglot$target.polyglot$setTokens(polyglot$tokens);
        }
    }

    @Unique
    private static HeiSecondaryIndex polyglot$findTarget(IElementSearch search) {
        if (!(search instanceof HeiElementSearchAccessor)) {
            return null;
        }
        Map<?, ?> searchables = ((HeiElementSearchAccessor) search).polyglot$searchables();
        Object noPrefix = searchables == null ? null : searchables.get(PrefixInfo.NO_PREFIX);
        return noPrefix instanceof HeiSecondaryIndex ? (HeiSecondaryIndex) noPrefix : null;
    }
}
