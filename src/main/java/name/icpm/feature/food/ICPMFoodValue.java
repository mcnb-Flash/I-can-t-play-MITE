package name.icpm.feature.food;

/**
 * 一份食物的 R196 六元组：{@code (satiation, nutrition, sugar, protein, essential_fats, phytonutrients)}。
 *
 * <p>判决源 {@code Item.setFoodValue(...)}（{@code Item.java:1232-1240}）。
 * {@code protein/essential_fats/phytonutrients} 在 R196 是 boolean 标记，实际入库时
 * 折算为 {@code nutrition * 8000}（{@code Item.java:1649-1661}）：
 * <pre>
 *   getProtein()          = hasProtein          ? getNutrition() * 8000 : 0
 *   getEssentialFats()    = hasEssentialFats    ? getNutrition() * 8000 : 0
 *   getPhytonutrients()   = hasPhytonutrients   ? getNutrition() * 8000 : 0
 * </pre>
 * 这里保留 boolean，是因为 {@code canIngest} 只关心「>0 与否」，而入库量要按当时的 nutrition 算。
 */
public final class ICPMFoodValue {

    public final int satiation;
    public final int nutrition;
    public final int sugar;
    public final boolean protein;
    public final boolean essentialFats;
    public final boolean phytonutrients;

    public ICPMFoodValue(int satiation, int nutrition, int sugar,
                         boolean protein, boolean essentialFats, boolean phytonutrients) {
        this.satiation = satiation;
        this.nutrition = nutrition;
        this.sugar = sugar;
        this.protein = protein;
        this.essentialFats = essentialFats;
        this.phytonutrients = phytonutrients;
    }

    /** 5 参数版（sugar = 0），对应 {@code Item.setFoodValue(int,int,boolean,boolean,boolean)}。 */
    public ICPMFoodValue(int satiation, int nutrition,
                         boolean protein, boolean essentialFats, boolean phytonutrients) {
        this(satiation, nutrition, 0, protein, essentialFats, phytonutrients);
    }

    /** {@code Item.getInsulinResponse() = (int)(sugar * 4.8f)}（{@code Item.java:1263}）。 */
    public int insulinResponse() {
        return (int) ((float) this.sugar * 4.8f);
    }

    /** {@code Item.getProtein()}：nutrition * 8000。 */
    public int proteinAmount() {
        return this.protein ? this.nutrition * 8000 : 0;
    }

    /** {@code Item.getEssentialFats()}。 */
    public int essentialFatsAmount() {
        return this.essentialFats ? this.nutrition * 8000 : 0;
    }

    /** {@code Item.getPhytonutrients()}。 */
    public int phytonutrientsAmount() {
        return this.phytonutrients ? this.nutrition * 8000 : 0;
    }

    @Override
    public String toString() {
        return "[" + this.satiation + "/" + this.nutrition + " sugar=" + this.sugar
                + (this.protein ? " P" : "") + (this.essentialFats ? " F" : "")
                + (this.phytonutrients ? " V" : "") + "]";
    }
}
