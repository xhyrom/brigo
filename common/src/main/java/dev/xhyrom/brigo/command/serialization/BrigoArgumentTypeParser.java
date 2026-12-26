package dev.xhyrom.brigo.command.serialization;

import com.mojang.brigadier.arguments.ArgumentType;
import dev.xhyrom.brigo.command.argument.*;
import me.lucko.commodore.file.ArgumentTypeParser;
import me.lucko.commodore.file.ParseException;
import me.lucko.commodore.file.TokenStream;

public class BrigoArgumentTypeParser implements ArgumentTypeParser {
    public static final BrigoArgumentTypeParser INSTANCE = new BrigoArgumentTypeParser();

    private BrigoArgumentTypeParser() {
    }

    @Override
    public boolean canParse(String namespace, String name) {
        return "brigo".equals(namespace) && get(name) != null;
    }

    @Override
    public ArgumentType<?> parse(String namespace, String name, TokenStream tokens) throws ParseException {
        ArgumentType<?> type = get(name);
        if (type == null) {
            throw tokens.createException("Unknown argument type: " + namespace + ":" + name);
        }
        return type;
    }

    private static ArgumentType<?> get(String name) {
        switch (name) {
            case "coordinate":
                return CoordinateArgumentType.coordinate();
            case "player":
                return PlayerArgumentType.player();
            case "entity":
                return EntityArgumentType.entity();
            case "entity_name":
                return EntityNameArgumentType.entityName();
            case "item":
                return ItemArgumentType.item();
            case "block":
                return BlockArgumentType.block();
            case "enchantment":
                return EnchantmentArgumentType.enchantment();
            case "effect":
                return EffectArgumentType.effect();
            case "particle":
                return ParticleArgumentType.particle();
            case "particle_mode":
                return ParticleModeArgumentType.particleMode();
            case "sound":
                return SoundArgumentType.sound();
            case "sound_category":
                return SoundCategoryArgumentType.soundCategory();
            case "locate_feature":
                return LocateFeatureArgumentType.locateFeature();
            case "objective":
                return ObjectiveArgumentType.objective();
            case "team":
                return TeamArgumentType.team();
            case "recipe":
                return RecipeArgumentType.recipe();
            case "advancement":
                return AdvancementArgumentType.advancement();
            case "score_holder":
                return ScoreHolderArgumentType.scoreHolder();
            case "scoreboard_operation":
                return ScoreboardOperationArgumentType.operation();
            case "scoreboard_slot":
                return ScoreboardSlotArgumentType.scoreboardSlot();
            case "command":
                return CommandNameArgumentType.command();
            case "game_rule":
                return GameRuleArgumentType.gameRule();
            case "item_slot":
                return ItemSlotArgumentType.itemSlot();
            case "fill_mode":
                return FillModeArgumentType.fillMode();
            case "setblock_mode":
                return SetBlockModeArgumentType.setBlockMode();
            case "clone_mask":
                return CloneMaskArgumentType.cloneMask();
            case "clone_mode":
                return CloneModeArgumentType.cloneMode();
            case "compare_mode":
                return CompareModeArgumentType.compareMode();
            case "team_option":
                return TeamOptionArgumentType.teamOption();
            case "score_criteria":
                return ScoreCriteriaArgumentType.scoreCriteria();
            case "stat_type":
                return StatTypeArgumentType.statType();
            default:
                return null;
        }
    }
}
