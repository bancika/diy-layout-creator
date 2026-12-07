/*

    DIY Layout Creator (DIYLC).
    Copyright (c) 2009-2025 held jointly by the individual authors.

    This file is part of DIYLC.

    DIYLC is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    DIYLC is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with DIYLC.  If not, see <http://www.gnu.org/licenses/>.

*/
package org.diylc.swing.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.Icon;
import javax.swing.JTextField;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import org.diylc.lang.LangUtil;
import org.diylc.utils.IconLoader;

public class SearchTextField extends JTextField {

  private static final long serialVersionUID = 1L;
  
  private boolean supportsQuickJump;
  private char shortcutKey;

  public SearchTextField(boolean supportsQuickJump, char shortcutKey, Consumer<String> searchAction) {
    super();
    this.supportsQuickJump = supportsQuickJump;
    this.shortcutKey = shortcutKey;
    
    addFocusListener(new FocusAdapter() {
      @Override
      public void focusGained(FocusEvent e) {
        repaint();
      }

      @Override
      public void focusLost(FocusEvent e) {
        repaint();
      }
    });

    getDocument().addDocumentListener(new DocumentListener() {

      public void changedUpdate(DocumentEvent e) {
        process();
      }

      public void removeUpdate(DocumentEvent e) {
        process();
      }

      public void insertUpdate(DocumentEvent e) {
        process();
      }

      public void process() {
        String text = getText();
        searchAction.accept(text);
      }
    });
  }

  @Override
  public void paint(Graphics g) {
    super.paint(g);

    Graphics2D g2d = (Graphics2D) g.create();
    try {
      if (this.getText().trim().length() == 0 && !this.hasFocus()) {
        // the look and feel only applies its text rendering hints while painting the field itself
        Map<?, ?> desktopHints =
            (Map<?, ?>) Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (desktopHints != null) {
          g2d.addRenderingHints(desktopHints);
        }
        g2d.setColor(getPlaceholderColor());
        g2d.setFont(this.getFont());
        String placeholder = supportsQuickJump
            ? String.format(LangUtil.translate("Search (press %s to jump here)"), shortcutKey)
            : LangUtil.translate("Search");
        g2d.drawString(placeholder, 4, 3 + this.getFont().getSize());
      }

      g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f));
      Icon icon = IconLoader.Search.getIcon(14);
      icon.paintIcon(this, g2d, this.getWidth() - 18,
          (this.getHeight() - icon.getIconHeight()) / 2);
    } finally {
      g2d.dispose();
    }
  }

  private static Color getPlaceholderColor() {
    Color color = UIManager.getColor("TextField.placeholderForeground");
    // Aqua has no placeholder color
    return color != null ? color : UIManager.getColor("TextField.inactiveForeground");
  }
}
