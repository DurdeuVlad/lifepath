package com.dwurdy.lifepath.compat;

/**
 * Vanilla method names as a Forge 1.20.1 installation has them at run time.
 *
 * <p>Forge 1.20.1 runs on SRG names ({@code m_6227_}) while this project is
 * written against Mojang names ({@code use}). Calls and mixins into vanilla
 * classes are translated by the build. A mixin into another mod's class is
 * not: the compiler cannot see that class, so it cannot know that the method
 * it overrides belongs to vanilla. Those mixins name it through these
 * constants. A wrong name does nothing and logs nothing, so check any new
 * entry against {@code namedToIntermediate.tsrg} in the build folder.
 */
public final class Srg {
	private Srg() {
	}

	/** {@code BlockBehaviour.use(BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)}. */
	public static final String USE = "m_6227_";
	/** {@code Item.useOn(UseOnContext)}. */
	public static final String USE_ON = "m_6225_";
	/** {@code Item.interactLivingEntity(ItemStack, Player, LivingEntity, InteractionHand)}. */
	public static final String INTERACT_LIVING_ENTITY = "m_6880_";
	/** {@code Slot.onTake(Player, ItemStack)}. */
	public static final String ON_TAKE = "m_142406_";
	/** {@code Entity.interactAt(Player, Vec3, InteractionHand)}. */
	public static final String INTERACT_AT = "m_7111_";
	/** {@code Mob.mobInteract(Player, InteractionHand)}. */
	public static final String MOB_INTERACT = "m_6071_";
	/** {@code Entity.startRiding(Entity)}. */
	public static final String START_RIDING = "m_20329_";
	/** {@code Entity.stopRiding()}. */
	public static final String STOP_RIDING = "m_8127_";
	/** {@code BreedGoal.breed()}. */
	public static final String BREED = "m_8026_";
	/** {@code Block.playerWillDestroy(Level, BlockPos, BlockState, Player)}. */
	public static final String PLAYER_WILL_DESTROY = "m_5707_";
	/** {@code LeadItem.bindPlayerMobs(Player, Level, BlockPos)}. */
	public static final String BIND_PLAYER_MOBS = "m_42829_";
	/** {@code Player.displayClientMessage(Component, boolean)}. */
	public static final String DISPLAY_CLIENT_MESSAGE = "m_5661_";
	/** {@code Inventory.setItem(int, ItemStack)}. */
	public static final String INVENTORY_SET_ITEM = "m_6836_";
	/** {@code ItemStack.hurt(int, RandomSource, ServerPlayer)}. */
	public static final String ITEM_HURT = "m_220157_";
	/** {@code ServerPlaceRecipe.handleRecipeClicked(Recipe, boolean)}. */
	public static final String HANDLE_RECIPE_CLICKED = "m_6024_";
}
