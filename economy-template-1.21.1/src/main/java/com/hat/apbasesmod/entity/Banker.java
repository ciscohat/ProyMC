package com.hat.apbasesmod.entity;

import com.hat.apbasesmod.economy.Coins;
import com.hat.apbasesmod.menu.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;

/**
 * Banquero: cambia diamantes por monedas (y no al revés) con la ventana de comercio de los aldeanos.
 * Se queda quieto en su lugar y no recibe daño; solo lo elimina un jugador en creativo o /kill.
 */
public class Banker extends AbstractVillager {
    /** Cuántos diamantes cuesta una moneda de cobre. Plata y oro salen de los valores de Coins. */
    private static final int DIAMONDS_PER_COPPER = 1;

    public Banker(EntityType<? extends Banker> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void registerGoals() {
        // Sin objetivos de caminar: se queda donde lo pusieron.
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    // --- Intercambios ---

    @Override
    protected void updateTrades() {
        MerchantOffers trades = getOffers();
        trades.add(sell(ModItems.COPPER_COIN, Coins.COPPER_VALUE));
        trades.add(sell(ModItems.SILVER_COIN, Coins.SILVER_VALUE));
        trades.add(sell(ModItems.GOLD_COIN, Coins.GOLD_VALUE));
    }

    /** Diamantes -> una moneda. Sin límite de usos, sin experiencia y sin variación de precio. */
    private static MerchantOffer sell(ItemLike coin, long value) {
        int diamonds = (int) (value * DIAMONDS_PER_COPPER);
        return new MerchantOffer(new ItemCost(Items.DIAMOND, diamonds), new ItemStack(coin), Integer.MAX_VALUE, 0, 0.0F);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading()) {
            return super.mobInteract(player, hand);
        }
        if (!level().isClientSide) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {}

    @Override
    public boolean showProgressBar() {
        return false; // sin barra de niveles de aldeano
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        offers = null; // se rearman siempre: si cambian los valores de las monedas, los banqueros ya puestos se actualizan
    }

    // --- Protección ---

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source)
                || !(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.isCreativePlayer());
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return false; // los zombis y saqueadores lo ignoran
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    // --- Sonidos de aldeano ---

    @Override
    protected SoundEvent getAmbientSound() {
        return isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }
}
