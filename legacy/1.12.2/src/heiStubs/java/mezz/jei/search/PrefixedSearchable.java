package mezz.jei.search;

import java.util.Set;
import mezz.jei.gui.ingredients.IIngredientListElement;

public abstract class PrefixedSearchable {
    public abstract void getSearchResults(String token, Set<IIngredientListElement<?>> results);
}
