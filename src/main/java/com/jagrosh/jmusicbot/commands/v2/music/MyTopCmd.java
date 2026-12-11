package com.jagrosh.jmusicbot.commands.v2.music;

import com.jagrosh.jdautilities.command.CommandEvent;
import com.jagrosh.jdautilities.command.SlashCommandEvent;
import com.jagrosh.jmusicbot.Bot;
import com.jagrosh.jmusicbot.stats.TrackStatsManager;
import net.dv8tion.jda.api.entities.Guild;
import net.dv8tion.jda.api.entities.MessageEmbed;
import net.dv8tion.jda.api.entities.User;

public class MyTopCmd extends AbstractTopCmd
{
	public MyTopCmd(Bot bot)
	{
		super(bot);
		this.name = "mytop";
		this.help = "mostra o seu ranking pessoal de músicas mais pedidas no servidor";
		this.aliases = new String[] { "mywrapped" };
	}

	@Override
	protected void execute(SlashCommandEvent event)
	{
		event.replyEmbeds(createEmbed(event.getGuild(), event.getUser())).queue();
	}

	@Override
	public void execute(CommandEvent event)
	{
		event.reply(createEmbed(event.getGuild(), event.getAuthor()));
	}

	private MessageEmbed createEmbed(Guild guild, User user)
	{
		TrackStatsManager stats = bot.getTrackStatsManager();
		long guildId = guild.getIdLong();
		long userId = user.getIdLong();
		return buildRankingEmbed("🎧 Wrapped Pessoal — " + user.getEffectiveName(),
				guild.getSelfMember().getColors().getPrimary(), stats.getUserTop(guildId, userId, DEFAULT_LIMIT),
				stats.getTotalUserPlays(guildId, userId), "Você ainda não pediu nenhuma música neste servidor.");
	}
}