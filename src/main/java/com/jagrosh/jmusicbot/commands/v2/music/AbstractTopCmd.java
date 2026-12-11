package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommand;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager.RankedTrack;
import net.dv8tion.jda.api.EmbedBuilder;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.interactions.InteractionContextType;

import java.awt.Color;
import java.util.List;

public abstract class AbstractTopCmd extends SlashCommand
{
	protected static final int DEFAULT_LIMIT = 10;
	protected final Bot bot;

	protected AbstractTopCmd(Bot bot)
	{
		this.bot = bot;
		this.contexts = new InteractionContextType[] { InteractionContextType.GUILD };
	}

	protected MessageEmbed buildRankingEmbed(String title, Color color, List<RankedTrack> ranking, int totalPlays,
			String emptyMessage)
	{
		EmbedBuilder eb = new EmbedBuilder().setTitle(title).setColor(color);

		if (ranking.isEmpty())
		{
			eb.setDescription(emptyMessage);
			return eb.build();
		}

		StringBuilder sb = new StringBuilder();
		for (int i = 0; i < ranking.size(); i++)
		{
			RankedTrack entry = ranking.get(i);
			String medal = switch (i) {
			case 0 -> "🥇";
			case 1 -> "🥈";
			case 2 -> "🥉";
			default -> "`#" + (i + 1) + "`";
			};

			String trackTitle = entry.meta().title();
			String key = entry.meta().key();
			String formattedName = key.startsWith("http") ? "[" + escapeMarkdown(trackTitle) + "](" + key + ")"
					: "**" + escapeMarkdown(trackTitle) + "**";

			sb.append(medal).append(" ").append(formattedName).append(" — **").append(entry.count())
					.append(entry.count() == 1 ? " play" : " plays").append("**\n");
		}

		eb.setDescription(sb.toString());
		eb.setFooter("Total de reproduções registradas: " + totalPlays);
		return eb.build();
	}

	private String escapeMarkdown(String text)
	{
		return text.replace("[", "\\[").replace("]", "\\]");
	}

	@Override
	protected void execute(SlashCommandEvent event)
	{
	}

	@Override
	protected void execute(CommandEvent event)
	{
	}
}