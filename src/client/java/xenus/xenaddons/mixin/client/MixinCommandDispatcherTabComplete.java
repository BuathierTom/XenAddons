package xenus.xenaddons.mixin.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.multiplayer.ClientSuggestionProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xenus.xenaddons.utils.PlayerTabComplete;

import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(value = CommandDispatcher.class, remap = false)
public abstract class MixinCommandDispatcherTabComplete<S> {

    @Inject(method = "getCompletionSuggestions(Lcom/mojang/brigadier/ParseResults;I)Ljava/util/concurrent/CompletableFuture;", at = @At("RETURN"), cancellable = true)
    private void xenaddons$playerTabComplete(ParseResults<S> parse, int cursor, CallbackInfoReturnable<CompletableFuture<Suggestions>> cir) {
        if (!(parse.getContext().getSource() instanceof ClientSuggestionProvider)) return;

        String input = parse.getReader().getString();
        if (cursor < 0 || cursor > input.length()) return;

        String beforeCursor = input.substring(0, cursor);
        List<String> suggestions = PlayerTabComplete.suggest(beforeCursor);
        if (suggestions == null) return;

        SuggestionsBuilder builder = new SuggestionsBuilder(beforeCursor, beforeCursor.lastIndexOf(' ') + 1);
        for (String suggestion : suggestions) builder.suggest(suggestion);
        Suggestions extra = builder.build();

        CompletableFuture<Suggestions> original = cir.getReturnValue();
        if (original == null) {
            cir.setReturnValue(CompletableFuture.completedFuture(extra));
            return;
        }

        cir.setReturnValue(original.handle((server, error) ->
                server == null ? extra : Suggestions.merge(input, List.of(server, extra))));
    }
}
