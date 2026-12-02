package org.diylc.core.gerber;

import java.awt.Graphics2D;
import java.util.EnumSet;
import java.util.Set;

import org.diylc.core.ComponentState;
import org.diylc.core.DrawingContext;

public interface IGerberComponentCustom extends IGerberComponent {
  
  void draw(Graphics2D g2d, ComponentState componentState, DrawingContext context,
      IGerberDrawingObserver gerberDrawingObserver);
  
  @Override
  default Set<GerberRenderMode> getGerberRenderModes() {
    return EnumSet.of(GerberRenderMode.Normal);
  }
}
