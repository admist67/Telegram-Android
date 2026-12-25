package org.telegram.mygram.theme;

import static org.telegram.ui.ActionBar.Theme.*;

import android.util.SparseArray;

import org.telegram.messenger.R;

import java.util.ArrayList;

/**
 * A color the user understands ("text of my messages") and all the theme keys that follow it.
 * The first key is the main one: its color is shown for the role.
 */
public enum ThemeRole {

    // main
    ACCENT(Group.MAIN, R.string.MyGramThemeRoleAccent),
    BACKGROUND(Group.MAIN, R.string.MyGramThemeRoleBackground,
        same(key_windowBackgroundWhite, key_dialogBackground, key_chats_menuBackground, key_actionBarDefaultSubmenuBackground,
            key_actionBarActionModeDefault, key_chat_topPanelBackground, key_iv_background, key_iv_navigationBackground, key_inappPlayerBackground,
            key_player_background, key_glass_targetMainTabs, key_glass_targetMainTopPanel)),
    BACKGROUND_GRAY(Group.MAIN, R.string.MyGramThemeRoleBackgroundGray,
        same(key_windowBackgroundGray, key_dialogBackgroundGray, key_graySection, key_iv_backgroundGray, key_dialogSearchBackground,
            key_chat_emojiSearchBackground, key_dialogGiftsBackground)),
    TEXT(Group.MAIN, R.string.MyGramThemeRoleText,
        same(key_windowBackgroundWhiteBlackText, key_dialogTextBlack, key_chats_name, key_chats_menuItemText, key_chats_menuName,
            key_actionBarDefaultSubmenuItem, key_player_actionBarTitle, key_player_actionBarItems, key_inappPlayerTitle, key_dialogSearchText,
            key_groupcreate_spanText, key_glass_tabUnselected, key_player_button),
        alpha(60, key_glass_defaultText),
        alpha(10, key_divider, key_dialogGrayLine, key_dialogShadowLine),
        alpha(6, key_listSelector, key_dialogButtonSelector)),
    TEXT_SECONDARY(Group.MAIN, R.string.MyGramThemeRoleTextSecondary,
        same(key_windowBackgroundWhiteGrayText, key_windowBackgroundWhiteGrayText2, key_windowBackgroundWhiteGrayText3,
            key_windowBackgroundWhiteGrayText4, key_windowBackgroundWhiteGrayText5, key_windowBackgroundWhiteGrayText6,
            key_windowBackgroundWhiteGrayText7, key_windowBackgroundWhiteGrayText8, key_windowBackgroundWhiteHintText,
            key_windowBackgroundWhiteGrayIcon, key_dialogTextGray, key_dialogTextGray2, key_dialogTextGray3, key_dialogTextGray4,
            key_dialogTextHint, key_dialogIcon, key_dialogSearchHint, key_dialogSearchIcon, key_chats_message, key_chats_message_threeLines,
            key_chats_messageArchived, key_chats_date, key_chats_muteIcon, key_chats_pinnedIcon, key_chats_menuItemIcon,
            key_actionBarDefaultSubmenuItemIcon, key_actionBarTabUnactiveText, key_graySectionText, key_chat_topPanelMessage,
            key_chat_topPanelClose, key_player_actionBarSubtitle, key_player_time, key_inappPlayerClose, key_inappPlayerPerformer,
            key_glass_defaultIcon, key_emptyListPlaceholder, key_chat_emojiSearchIcon, key_radioBackground, key_dialogRadioBackground,
            key_checkboxSquareUnchecked, key_dialogCheckboxSquareUnchecked),
        alpha(60, key_switchTrack, key_switch2Track),
        alpha(40, key_windowBackgroundWhiteInputField, key_dialogInputField, key_fastScrollInactive, key_player_progressBackground)),
    HEADER(Group.MAIN, R.string.MyGramThemeRoleHeader,
        same(key_actionBarDefault, key_actionBarDefaultArchived, key_avatar_backgroundActionBarBlue, key_avatar_backgroundInProfileBlue)),
    HEADER_TEXT(Group.MAIN, R.string.MyGramThemeRoleHeaderText,
        same(key_actionBarDefaultTitle, key_actionBarDefaultIcon, key_actionBarDefaultSearch, key_actionBarDefaultArchivedTitle,
            key_actionBarDefaultArchivedIcon, key_actionBarDefaultArchivedSearch, key_avatar_actionBarIconBlue, key_profile_title),
        alpha(62, key_actionBarDefaultSubtitle, key_avatar_subtitleInProfileBlue, key_profile_status),
        alpha(55, key_actionBarDefaultSearchPlaceholder, key_actionBarDefaultArchivedSearchPlaceholder),
        alpha(10, key_actionBarDefaultSelector, key_actionBarDefaultArchivedSelector, key_avatar_actionBarSelectorBlue)),

    // elements
    LINKS(Group.ELEMENTS, R.string.MyGramThemeRoleLinks,
        same(key_windowBackgroundWhiteBlueHeader, key_windowBackgroundWhiteBlueText, key_windowBackgroundWhiteBlueText2,
            key_windowBackgroundWhiteBlueText3, key_windowBackgroundWhiteBlueText4, key_windowBackgroundWhiteBlueText5,
            key_windowBackgroundWhiteBlueText6, key_windowBackgroundWhiteBlueText7, key_windowBackgroundWhiteBlueButton,
            key_windowBackgroundWhiteBlueIcon, key_windowBackgroundWhiteLinkText, key_windowBackgroundWhiteValueText, key_dialogTextLink,
            key_dialogTextBlue, key_dialogTextBlue2, key_dialogTextBlue4, key_dialogButton, key_chats_nameMessage,
            key_chats_nameMessage_threeLines, key_windowBackgroundWhiteInputFieldActivated, key_dialogInputFieldActivated),
        alpha(20, key_windowBackgroundWhiteLinkSelection, key_dialogLinkSelection)),
    TABS(Group.ELEMENTS, R.string.MyGramThemeRoleTabs,
        same(key_glass_tabSelected, key_glass_tabSelectedText, key_actionBarTabActiveText, key_actionBarTabLine, key_profile_tabSelectedText,
            key_profile_tabSelectedLine, key_chats_tabUnreadActiveBackground, key_chat_emojiPanelIconSelected),
        alpha(12, key_actionBarTabSelector, key_profile_tabSelector)),
    BUTTON(Group.ELEMENTS, R.string.MyGramThemeRoleButton,
        same(key_featuredStickers_addButton, key_featuredStickers_addButton2, key_chats_actionBackground, key_dialogFloatingButton,
            key_passport_authorizeBackground, key_picker_enabledButton),
        darker(12, key_featuredStickers_addButtonPressed, key_chats_actionPressedBackground, key_dialogFloatingButtonPressed,
            key_passport_authorizeBackgroundSelected)),
    BUTTON_TEXT(Group.ELEMENTS, R.string.MyGramThemeRoleButtonText,
        same(key_featuredStickers_buttonText, key_chats_actionIcon, key_dialogFloatingIcon, key_passport_authorizeText,
            key_featuredStickers_buttonProgress)),
    CONTROLS(Group.ELEMENTS, R.string.MyGramThemeRoleControls,
        same(key_switchTrackChecked, key_switchTrackBlueChecked, key_radioBackgroundChecked, key_dialogRadioBackgroundChecked, key_checkbox,
            key_checkboxSquareBackground, key_dialogCheckboxSquareBackground, key_dialogRoundCheckBox, key_player_progress,
            key_player_buttonActive, key_dialogLineProgress, key_progressCircle, key_contextProgressOuter1, key_fastScrollActive,
            key_chat_attachCheckBoxBackground)),
    BADGE(Group.ELEMENTS, R.string.MyGramThemeRoleBadge,
        same(key_chats_unreadCounter, key_topics_unreadCounter, key_chat_goDownButtonCounterBackground)),
    BADGE_MUTED(Group.ELEMENTS, R.string.MyGramThemeRoleBadgeMuted,
        same(key_chats_unreadCounterMuted, key_chats_tabUnreadUnactiveBackground)),
    BADGE_TEXT(Group.ELEMENTS, R.string.MyGramThemeRoleBadgeText,
        same(key_chats_unreadCounterText, key_chat_goDownButtonCounter)),
    CHECKS(Group.ELEMENTS, R.string.MyGramThemeRoleChecks,
        same(key_chats_sentReadCheck, key_chats_sentCheck, key_chats_sentClock)),
    ONLINE(Group.ELEMENTS, R.string.MyGramThemeRoleOnline,
        same(key_chats_onlineCircle, key_windowBackgroundWhiteGreenText, key_windowBackgroundWhiteGreenText2)),
    DANGER(Group.ELEMENTS, R.string.MyGramThemeRoleDanger,
        same(key_text_RedRegular, key_text_RedBold, key_fill_RedNormal, key_chats_draft, key_chats_sentError),
        darker(8, key_fill_RedDark)),

    // my messages
    OUT_BUBBLE(Group.OUT, R.string.MyGramThemeRoleOutBubble,
        same(key_chat_outBubble),
        darker(8, key_chat_outBubbleSelected)),
    OUT_BUBBLE_2(Group.OUT, R.string.MyGramThemeRoleOutBubble2, same(key_chat_outBubbleGradient1)),
    OUT_BUBBLE_3(Group.OUT, R.string.MyGramThemeRoleOutBubble3, same(key_chat_outBubbleGradient2)),
    OUT_BUBBLE_4(Group.OUT, R.string.MyGramThemeRoleOutBubble4, same(key_chat_outBubbleGradient3)),
    OUT_TEXT(Group.OUT, R.string.MyGramThemeRoleMessageText,
        same(key_chat_messageTextOut, key_chat_outReplyMessageText, key_chat_outFileNameText, key_chat_outAudioTitleText)),
    OUT_SECONDARY(Group.OUT, R.string.MyGramThemeRoleMessageTime,
        same(key_chat_outTimeText, key_chat_outTimeSelectedText, key_chat_outViews, key_chat_outViewsSelected, key_chat_outMenu,
            key_chat_outMenuSelected, key_chat_outFileInfoText, key_chat_outFileInfoSelectedText, key_chat_outAudioPerformerText,
            key_chat_outAudioPerformerSelectedText, key_chat_outAudioDurationText, key_chat_outAudioDurationSelectedText,
            key_chat_outContactPhoneText, key_chat_outContactPhoneSelectedText, key_chat_outVenueInfoText,
            key_chat_outVenueInfoSelectedText, key_chat_outReplyMediaMessageText, key_chat_outReplyMediaMessageSelectedText,
            key_chat_outAdminText, key_chat_outAdminSelectedText),
        alpha(60, key_chat_outVoiceSeekbar, key_chat_outVoiceSeekbarSelected, key_chat_outAudioSeekbar, key_chat_outAudioSeekbarSelected,
            key_chat_outAudioCacheSeekbar)),
    OUT_ACCENT(Group.OUT, R.string.MyGramThemeRoleMessageAccent,
        same(key_chat_messageLinkOut, key_chat_outReplyLine, key_chat_outReplyLine2, key_chat_outReplyNameText, key_chat_outForwardedNameText,
            key_chat_outViaBotNameText, key_chat_outPreviewLine, key_chat_outSiteNameText, key_chat_outInstant, key_chat_outInstantSelected,
            key_chat_outPreviewInstantText, key_chat_outContactNameText, key_chat_outQuote, key_chat_outLoader, key_chat_outLoaderSelected,
            key_chat_outVoiceSeekbarFill, key_chat_outAudioSeekbarFill, key_chat_outFileProgress, key_chat_outContactBackground),
        alpha(20, key_chat_outLinkSelectBackground, key_chat_outReactionButtonBackground, key_chat_outTextSelectionHighlight,
            key_chat_outFileBackground)),
    OUT_CHECK(Group.OUT, R.string.MyGramThemeRoleMessageCheck,
        same(key_chat_outSentCheckRead, key_chat_outSentCheckReadSelected, key_chat_outSentCheck, key_chat_outSentCheckSelected,
            key_chat_outSentClock, key_chat_outSentClockSelected)),

    // messages of others
    IN_BUBBLE(Group.IN, R.string.MyGramThemeRoleInBubble,
        same(key_chat_inBubble),
        darker(6, key_chat_inBubbleSelected)),
    IN_TEXT(Group.IN, R.string.MyGramThemeRoleMessageText,
        same(key_chat_messageTextIn, key_chat_inReplyMessageText, key_chat_inFileNameText, key_chat_inAudioTitleText)),
    IN_SECONDARY(Group.IN, R.string.MyGramThemeRoleMessageTime,
        same(key_chat_inTimeText, key_chat_inTimeSelectedText, key_chat_inViews, key_chat_inViewsSelected, key_chat_inMenu,
            key_chat_inMenuSelected, key_chat_inFileInfoText, key_chat_inFileInfoSelectedText, key_chat_inAudioPerformerText,
            key_chat_inAudioPerformerSelectedText, key_chat_inAudioDurationText, key_chat_inAudioDurationSelectedText,
            key_chat_inContactPhoneText, key_chat_inContactPhoneSelectedText, key_chat_inVenueInfoText,
            key_chat_inVenueInfoSelectedText, key_chat_inReplyMediaMessageText, key_chat_inReplyMediaMessageSelectedText,
            key_chat_inAdminText, key_chat_inAdminSelectedText),
        alpha(60, key_chat_inVoiceSeekbar, key_chat_inVoiceSeekbarSelected, key_chat_inAudioSeekbar, key_chat_inAudioSeekbarSelected,
            key_chat_inAudioCacheSeekbar)),
    IN_ACCENT(Group.IN, R.string.MyGramThemeRoleMessageAccent,
        same(key_chat_messageLinkIn, key_chat_inReplyLine, key_chat_inReplyNameText, key_chat_inForwardedNameText, key_chat_inViaBotNameText,
            key_chat_inPreviewLine, key_chat_inSiteNameText, key_chat_inInstant, key_chat_inInstantSelected, key_chat_inPreviewInstantText,
            key_chat_inContactNameText, key_chat_inQuote, key_chat_inLoader, key_chat_inLoaderSelected, key_chat_inVoiceSeekbarFill,
            key_chat_inAudioSeekbarFill, key_chat_inFileProgress, key_chat_inContactBackground),
        alpha(20, key_chat_linkSelectBackground, key_chat_inReactionButtonBackground, key_chat_inTextSelectionHighlight,
            key_chat_textSelectBackground, key_chat_inFileBackground)),

    // the rest of the chat
    SERVICE(Group.CHAT, R.string.MyGramThemeRoleService,
        same(key_chat_serviceBackground),
        darker(10, key_chat_serviceBackgroundSelected)),
    SERVICE_TEXT(Group.CHAT, R.string.MyGramThemeRoleServiceText,
        same(key_chat_serviceText, key_chat_serviceLink, key_chat_serviceIcon)),
    PANEL(Group.CHAT, R.string.MyGramThemeRolePanel,
        same(key_chat_messagePanelBackground, key_chat_emojiPanelBackground)),
    PANEL_TEXT(Group.CHAT, R.string.MyGramThemeRolePanelText,
        same(key_chat_messagePanelText)),
    PANEL_ICONS(Group.CHAT, R.string.MyGramThemeRolePanelIcons,
        same(key_chat_messagePanelIcons, key_chat_messagePanelHint, key_chat_emojiPanelIcon, key_chat_emojiBottomPanelIcon,
            key_chat_replyPanelClose)),
    SEND(Group.CHAT, R.string.MyGramThemeRoleSend,
        same(key_chat_messagePanelSend, key_chat_messagePanelCursor, key_chat_messagePanelVoiceBackground, key_chat_replyPanelIcons,
            key_chat_replyPanelName, key_chat_replyPanelLine, key_chat_topPanelLine, key_chat_topPanelTitle));

    public enum Group {
        MAIN(R.string.MyGramThemeGroupMain),
        ELEMENTS(R.string.MyGramThemeGroupElements),
        OUT(R.string.MyGramThemeGroupOut),
        IN(R.string.MyGramThemeGroupIn),
        CHAT(R.string.MyGramThemeGroupChat);

        public final int title;

        Group(int title) {
            this.title = title;
        }

        public ArrayList<ThemeRole> roles() {
            final ArrayList<ThemeRole> result = new ArrayList<>();
            for (ThemeRole role : ThemeRole.values()) {
                if (role.group == this) {
                    result.add(role);
                }
            }
            return result;
        }
    }

    private static final int SAME = 0, ALPHA = 1, DARKER = 2;

    /** Keys whose color is made from the color of the role in one way. */
    private static class Keys {
        final int mode;
        final float amount;
        final int[] keys;

        Keys(int mode, float amount, int[] keys) {
            this.mode = mode;
            this.amount = amount;
            this.keys = keys;
        }
    }

    private static Keys same(int... keys) {
        return new Keys(SAME, 0, keys);
    }

    private static Keys alpha(int percent, int... keys) {
        return new Keys(ALPHA, percent / 100f, keys);
    }

    private static Keys darker(int percent, int... keys) {
        return new Keys(DARKER, percent / 100f, keys);
    }

    public final Group group;
    public final int title;
    private final Keys[] keys;

    ThemeRole(Group group, int title, Keys... keys) {
        this.group = group;
        this.title = title;
        this.keys = keys;
    }

    /** -1 for {@link #ACCENT}: it has no key, it recolors the base theme. */
    public int mainKey() {
        return keys.length == 0 ? -1 : keys[0].keys[0];
    }

    /** Only the bubbles of service messages may be see-through. */
    public boolean hasAlpha() {
        return this == SERVICE;
    }

    public interface KeyConsumer {
        void accept(int key, int color);
    }

    /** All the keys of the role with their colors when the role has the given color. */
    public void forEach(int color, KeyConsumer consumer) {
        for (Keys part : keys) {
            final int result = derive(color, part);
            for (int key : part.keys) {
                consumer.accept(key, result);
            }
        }
    }

    private static int derive(int color, Keys part) {
        if (part.mode == ALPHA) {
            return ThemeColorMath.withAlpha(color, part.amount);
        } else if (part.mode == DARKER) {
            return ThemeColorMath.darker(color, part.amount);
        }
        return color;
    }

    private static SparseArray<ThemeRole> byKey;

    public static ThemeRole ofKey(int key) {
        if (byKey == null) {
            final SparseArray<ThemeRole> map = new SparseArray<>();
            for (ThemeRole role : values()) {
                for (Keys part : role.keys) {
                    for (int k : part.keys) {
                        map.put(k, role);
                    }
                }
            }
            byKey = map;
        }
        return byKey.get(key);
    }
}
