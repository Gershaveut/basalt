package org.gershaveut.basalt.view.tool.file;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTextArea;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.event.EventListenerList;

import org.apache.commons.io.FilenameUtils;
import org.commonmark.Extension;
import org.commonmark.ext.image.attributes.ImageAttributesExtension;
import org.commonmark.node.Image;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.gershaveut.basalt.ApplicationUtil;
import org.gershaveut.basalt.model.file.SFile;
import org.gershaveut.basalt.view.ApplicationFrame;
import org.gershaveut.basalt.view.DebugModeListener;
import org.gershaveut.basalt.view.Icons;
import org.gershaveut.basalt.view.tool.AbstractTool;
import org.gershaveut.basalt_share.Util;
import org.gershaveut.basalt_share.model.Comment;
import org.gershaveut.basalt_share.model.Person;
import org.gershaveut.basalt_share.model.Role;
import org.springframework.core.io.Resource;
import org.springframework.data.util.Pair;
import org.springframework.data.web.PagedModel;

import com.javadocking.dockable.DockingMode;

import jakarta.annotation.Nullable;

public class FileTool extends AbstractTool implements DebugModeListener {
    private final EventListenerList listeners = new EventListenerList();

    private static final int ICON_SIZE = 20;

    private final JTextArea inputArea;
    private final JEditorPane previewPane;
    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;

    private final JScrollPane commentsScrollPane;
    private final JLabel pageLabel;

    private @Nullable Comment currentComment;

    private final JPopupMenu commentPopupMenu;

    private final JSeparator menuSeparator;
    private final JMenuItem editComment;
    private final JMenuItem deleteComment;

    private final JPanel optionPanel;

    private final SFile file;
    private final Person clientPerson;

    private PagedModel.PageMetadata pageMetadata = new PagedModel.PageMetadata(0, 0, 0, 0);
    private long currentPage;

    private boolean saved;

    public FileTool(SFile file, @Nullable Resource resource, ApplicationFrame applicationFrame, Person clientPerson) {
        this.setLayout(new BorderLayout());

        this.setPreferredSize(ApplicationUtil.BOX_WINDOW_DIMENSION_TOOL);

        this.file = file;
        this.clientPerson = clientPerson;

        optionPanel = new JPanel();

        var cardLayout = new CardLayout();

        var cardPanel = new JPanel(cardLayout);
        var editPanel = new JPanel(new BorderLayout());
        var previewPanel = new JPanel(new BorderLayout());
        var bothPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        var commentsPanel = new JPanel(new BorderLayout());

        var text = "";

        try {
            if (resource != null)
                text = resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }

        this.inputArea = new JTextArea(text);
        this.previewPane = new JEditorPane();

        var buttonGroup = new ButtonGroup();

        var editButton = getResizeButton(new JToggleButton(Icons.EDIT.getIcon(ICON_SIZE)));
        var previewButton = getResizeButton(new JToggleButton(Icons.PREVIEW.getIcon(ICON_SIZE)));
        var bothButton = getResizeButton(new JToggleButton(Icons.STACK.getIcon(ICON_SIZE)));
        var commentsButton = getResizeButton(new JToggleButton(Icons.FORUM.getIcon(ICON_SIZE)));
        var saveButton = getResizeButton(new JButton(Icons.SAVE.getIcon(ICON_SIZE)));

        saveButton.setEnabled(ApplicationUtil.accessFile(clientPerson, file));

        saveButton.setAlignmentX(Container.RIGHT_ALIGNMENT);

        buttonGroup.add(editButton);
        buttonGroup.add(previewButton);
        buttonGroup.add(bothButton);
        buttonGroup.add(commentsButton);

        var extensions = List.<Extension>of(ImageAttributesExtension.create());

        markdownParser = Parser.builder().extensions(extensions).build();
        htmlRenderer = HtmlRenderer.builder().extensions(extensions).build();

        // ввод
        inputArea.setFont(new Font("Monospaced", Font.PLAIN, 14));
        var inputScroll = new JScrollPane(inputArea);

        // предпросмотр
        previewPane.setContentType("text/html");
        previewPane.setEditable(false);
        var previewScroll = new JScrollPane(previewPane);

        editButton.addActionListener(e -> {
            cardLayout.show(cardPanel, "edit");

            editPanel.add(inputScroll);
        });
        previewButton.addActionListener(e -> {
            cardLayout.show(cardPanel, "preview");

            previewPanel.add(previewScroll);
        });
        bothButton.addActionListener(e -> {
            cardLayout.show(cardPanel, "both");

            bothPanel.add(inputScroll);
            bothPanel.add(previewScroll);
        });
        saveButton.addActionListener(e -> {
            save();
        });
        commentsButton.addActionListener(e -> {
            cardLayout.show(cardPanel, "comments");

            openComments(currentPage);
        });

        this.commentsScrollPane = new JScrollPane(Box.createVerticalBox());

        var optionPanelComments = new JPanel();

        pageLabel = new JLabel();

        var scrollEndButton = new JButton("↓");
        var firstButton = new JButton("<<");
        var previousButton = new JButton("<");
        var nextButton = new JButton(">");
        var lastButton = new JButton(">>");
        var createButton = new JButton("+");

        optionPanelComments.add(scrollEndButton);
        optionPanelComments.add(firstButton);
        optionPanelComments.add(previousButton);
        optionPanelComments.add(pageLabel);
        optionPanelComments.add(nextButton);
        optionPanelComments.add(lastButton);
        optionPanelComments.add(createButton);

        scrollEndButton.addActionListener(e1 -> {
            var verticalScrollBar = commentsScrollPane.getVerticalScrollBar();

            verticalScrollBar.setValue(verticalScrollBar.getMaximum());
        });

        firstButton.addActionListener(e1 -> {
            openComments(0);
        });

        previousButton.addActionListener(e1 -> {
            openComments(Math.max(0, currentPage - 1));
        });

        nextButton.addActionListener(e1 -> {
            openComments(Math.min(pageMetadata.totalPages() - 1, currentPage + 1));
        });

        lastButton.addActionListener(e1 -> {
            openComments(pageMetadata.totalPages() - 1);
        });

        createButton.addActionListener(e1 -> {
            var commentText = JOptionPane.showInputDialog(this, "Введите комментарий", "Создание комментария", JOptionPane.PLAIN_MESSAGE);

            if (commentText == null)
                return;

            for (FileListener listener : listeners.getListeners(FileListener.class)) {
                listener.addComment(commentText, pageMetadata.totalPages());
            }
        });

        commentsPanel.add(optionPanelComments, BorderLayout.SOUTH);
        commentsPanel.add(commentsScrollPane, BorderLayout.CENTER);

        commentPopupMenu = new JPopupMenu();

        var openProfile = new JMenuItem("Открыть профиль");
        menuSeparator = new JSeparator();
        editComment = new JMenuItem("Редактировать комментарий");
        deleteComment = new JMenuItem("Удалить комментарий");

        openProfile.addActionListener(e -> {
            for (FileListener listener : listeners.getListeners(FileListener.class)) {
                assert currentComment != null;
                listener.openProfile(currentComment.getPerson().getId());
            }
        });

        editComment.addActionListener(e -> {
            var commentText = JOptionPane.showInputDialog(this, "Введите комментарий", "Редактирование комментария", JOptionPane.PLAIN_MESSAGE);

            if (commentText == null)
                return;

            for (FileListener listener : listeners.getListeners(FileListener.class)) {
                assert currentComment != null;
                listener.editComment(currentComment.getId(), commentText, currentPage);
            }
        });

        deleteComment.addActionListener(e -> {
            for (FileListener listener : listeners.getListeners(FileListener.class)) {
                assert currentComment != null;
                listener.deleteComment(currentComment.getId(), currentPage);
            }
        });

        commentPopupMenu.add(openProfile);
        commentPopupMenu.add(menuSeparator);
        commentPopupMenu.add(editComment);
        commentPopupMenu.add(deleteComment);

        optionPanel.add(editButton);
        optionPanel.add(previewButton);
        optionPanel.add(bothButton);
        optionPanel.add(commentsButton);
        optionPanel.add(saveButton);

        cardPanel.add(editPanel, "edit");
        cardPanel.add(previewPanel, "preview");
        cardPanel.add(bothPanel, "both");
        cardPanel.add(commentsPanel, "comments");

        add(optionPanel, BorderLayout.NORTH);
        add(cardPanel, BorderLayout.CENTER);

        editButton.doClick();

        ApplicationUtil.addDocumentListener(inputArea.getDocument(), () -> {
            updatePreview();
            setSaveIndicator(true);
        });

        ApplicationUtil.registerActionMap(inputArea, this.getID(), KeyStroke.getKeyStroke(KeyEvent.VK_S, KeyEvent.CTRL_DOWN_MASK), this::save);

        updatePreview();

        applicationFrame.addDebugModeListener(this);
    }

    public void setComments(PagedModel<Comment> comments, long currentPage, Consumer<Pair<Long, Consumer<Person>>> getPerson) {
        this.currentPage = currentPage;
        this.pageMetadata = comments.getMetadata();

        pageLabel.setText((currentPage + 1) + " / " + pageMetadata.totalPages());

        var commentsPanel = (JComponent) commentsScrollPane.getViewport().getView();

        commentsPanel.removeAll();

        comments.getContent().forEach(comment -> {
            var commentPanel = new JPanel(new BorderLayout());

            var headerPanel = new JPanel(new BorderLayout());
            var optionsButton = new JButton("...");

            optionsButton.addActionListener(e -> {
                currentComment = comment;

                var hasAccess = ApplicationUtil.hasRole(clientPerson, Role.MODERATOR) || comment.getPerson().getId() == clientPerson.getId();

                menuSeparator.setVisible(hasAccess);
                editComment.setVisible(hasAccess);
                deleteComment.setVisible(hasAccess);

                commentPopupMenu.show(optionsButton, 0, optionsButton.getHeight());
            });

            getPerson.accept(Pair.of(1L, (person) -> {
                headerPanel.add(new JLabel(person.getUsername()), BorderLayout.WEST);

                commentsPanel.revalidate();
            }));

            headerPanel.add(optionsButton, BorderLayout.EAST);

            commentPanel.add(headerPanel, BorderLayout.PAGE_START);

            var textArea = new JTextArea(comment.getText());
            textArea.setLineWrap(true);
            textArea.setEditable(false);

            commentPanel.add(textArea, BorderLayout.CENTER);

            var bottomLabel = new JLabel();

            if (comment.getLastUpdated() != null)
                bottomLabel.setText(comment.getLastUpdated().format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)));

            if (comment.isEdited())
                bottomLabel.setText(bottomLabel.getText() + " изменено");

            commentPanel.add(bottomLabel, BorderLayout.PAGE_END);

            commentsPanel.add(commentPanel);
            commentsPanel.add(new JSeparator());
        });

        var verticalScrollBar = commentsScrollPane.getVerticalScrollBar();

        verticalScrollBar.setValue(0);

        commentsPanel.revalidate();
    }

    private void openComments(long page) {
        for (FileListener listener : listeners.getListeners(FileListener.class)) {
            listener.openComments(page);
        }
    }

    private AbstractButton getResizeButton(AbstractButton button) {
        var buttonSize = (int) (ICON_SIZE * 1.5);

        button.setPreferredSize(new Dimension(buttonSize, buttonSize));

        return button;
    }

    private void setSaveIndicator(boolean visibly) {
        var newTitle = getTitle();

        if (visibly)
            newTitle = newTitle + "*";

        getDelegate().setTitle(newTitle);

        saved = !visibly;
    }

    private void updatePreview() {
        String markdownText = inputArea.getText();
        Node document = markdownParser.parse(markdownText);

        try {
            for (var child = document.getFirstChild().getFirstChild(); child != null; child = child.getNext()) {
                if (child instanceof Image image) {
                    var dest = image.getDestination();
                    var path = Util.cachePrefix(dest);

                    image.setDestination("file://" + path);

                    if (Files.exists(Path.of(path)) || !Set.of("png", "jpg", "jpeg", "gif").contains(FilenameUtils.getExtension(dest))) continue;

                    for (FileListener listener : listeners.getListeners(FileListener.class)) {
                        listener.loadImage(dest);
                    }
                }
            }
        } catch (Exception _) {
        }

        String html = htmlRenderer.render(document);
        previewPane.setText("<html><body>" + html + "</body></html>");
    }

    public void save() {
        if (!saved) {
            for (FileListener listener : listeners.getListeners(FileListener.class)) {
                listener.onSave(getText());
            }

            setSaveIndicator(false);
        }
    }

    public String getText() {
        return inputArea.getText();
    }

    public void addFileListener(FileListener fileListener) {
        listeners.add(FileListener.class, fileListener);
    }

    public void removeFileListener(FileListener fileListener) {
        listeners.remove(FileListener.class, fileListener);
    }

    @Override
    public String getID() {
        return "markdown_editor " + file.getId();
    }

    @Override
    public String getTitle() {
        return file.getName();
    }

    @Override
    public int getDockingModes() {
        return DockingMode.ALL;
    }

    @Override
    public ImageIcon getIconOriginal() {
        return Icons.EDIT_NOTE.getIcon();
    }

    @Override
    public void debugEnabled() {
        var debugText = new JLabel("Id: " + file.getId());

        optionPanel.add(debugText);
    }
}
