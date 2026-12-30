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
package org.diylc.swing.plugins.edit;

import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.ClipboardOwner;
import java.awt.datatransfer.FlavorEvent;
import java.awt.datatransfer.FlavorListener;
import java.awt.datatransfer.Transferable;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

import javax.swing.Action;

import org.diylc.appframework.undo.IUndoListener;
import org.diylc.appframework.undo.UndoHandler;

import org.diylc.clipboard.ComponentTransferable;
import org.diylc.common.AlignmentMode;
import org.diylc.common.DistributionMode;
import org.diylc.common.EventType;
import org.diylc.common.IComponentTransformer;
import org.diylc.common.IPlugIn;
import org.diylc.common.IPlugInPort;
import org.diylc.core.ExpansionMode;
import org.diylc.core.Project;
import org.diylc.presenter.AlignmentManager;
import org.diylc.swing.ActionFactory;
import org.diylc.swing.ISwingUI;
import org.diylc.swing.actions.FindAction;
import org.diylc.swing.actions.FlexibleLeadsAction;
import org.diylc.swing.actions.RenumberAction;
import org.diylc.swing.actions.edit.AlignSelectionAction;
import org.diylc.swing.actions.edit.BringToFrontAction;
import org.diylc.swing.actions.edit.CopyAction;
import org.diylc.swing.actions.edit.CutAction;
import org.diylc.swing.actions.edit.DeleteSelectionAction;
import org.diylc.swing.actions.edit.DistributeSelectionAction;
import org.diylc.swing.actions.edit.DuplicateAction;
import org.diylc.swing.actions.edit.EditSelectionAction;
import org.diylc.swing.actions.edit.ExpandSelectionAction;
import org.diylc.swing.actions.edit.GroupAction;
import org.diylc.swing.actions.edit.MirrorSelectionAction;
import org.diylc.swing.actions.edit.NudgeAction;
import org.diylc.swing.actions.edit.PasteAction;
import org.diylc.swing.actions.edit.RotateSelectionAction;
import org.diylc.swing.actions.edit.SaveAsBlockAction;
import org.diylc.swing.actions.edit.SaveAsTemplateAction;
import org.diylc.swing.actions.edit.SendToBackAction;
import org.diylc.swing.actions.edit.UngroupAction;
import org.diylc.utils.IconLoader;

public class EditMenuPlugin implements IPlugIn, ClipboardOwner {

  private static final String EDIT_TITLE = "Edit";
  private static final String TRANSFORM_TITLE = "Transform Selection";
  private static final String ALIGN_TITLE = "Align & Distribute";
  private static final String RENUMBER_TITLE = "Renumber Selection";
  private static final String EXPAND_TITLE = "Expand Selection";

  private IPlugInPort plugInPort;
  private ISwingUI swingUI;

  private Clipboard clipboard;

  private CutAction cutAction;
  private CopyAction copyAction;
  private PasteAction pasteAction;
  private DuplicateAction duplicateAction;
  private EditSelectionAction editSelectionAction;
  private DeleteSelectionAction deleteSelectionAction;
  private GroupAction groupAction;
  private UngroupAction ungroupAction;
  private SendToBackAction sendToBackAction;
  private BringToFrontAction bringToFrontAction;
  private NudgeAction nudgeAction;
  private RenumberAction renumberXAxisAction;
  private RenumberAction renumberYAxisAction;
  private ExpandSelectionAction expandSelectionAllAction;
  private ExpandSelectionAction expandSelectionImmediateAction;
  private ExpandSelectionAction expandSelectionSameTypeAction;
  private SaveAsTemplateAction saveAsTemplateAction;
  private SaveAsBlockAction saveAsBlockAction;
  private RotateSelectionAction rotateClockwiseAction;
  private RotateSelectionAction rotateCounterClockwiseAction;
  private MirrorSelectionAction mirrorHorizontallyAction;
  private MirrorSelectionAction mirrorVerticallyAction;
  private FindAction findAction;
  private FlexibleLeadsAction flexibleLeadsAction;
  private Map<AlignmentMode, AlignSelectionAction> alignActions =
      new EnumMap<AlignmentMode, AlignSelectionAction>(AlignmentMode.class);
  private Map<DistributionMode, DistributeSelectionAction> distributeActions =
      new EnumMap<DistributionMode, DistributeSelectionAction>(DistributionMode.class);

  private UndoHandler<Project> undoHandler;

  public EditMenuPlugin(ISwingUI swingUI) {
    this.swingUI = swingUI;
    // SecurityManager securityManager = System.getSecurityManager();
    // if (securityManager != null) {
    // try {
    // securityManager.checkSystemClipboardAccess();
    // } catch (Exception e) {
    // e.printStackTrace();
    // }
    // }
    clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
    undoHandler = new UndoHandler<Project>(new IUndoListener<Project>() {

      @Override
      public void actionPerformed(Project currentState) {
        plugInPort.loadProject(currentState, false, null);
      }
    });
    clipboard.addFlavorListener(new FlavorListener() {

      @Override
      public void flavorsChanged(FlavorEvent e) {
        refreshActions();
      }
    });
  }

  public CutAction getCutAction() {
    if (cutAction == null) {
      cutAction = ActionFactory.getInstance().createCutAction(plugInPort, clipboard, this);
    }
    return cutAction;
  }

  public CopyAction getCopyAction() {
    if (copyAction == null) {
      copyAction = ActionFactory.getInstance().createCopyAction(plugInPort, clipboard, this);
    }
    return copyAction;
  }

  public PasteAction getPasteAction() {
    if (pasteAction == null) {
      pasteAction = ActionFactory.getInstance().createPasteAction(plugInPort, clipboard);
    }
    return pasteAction;
  }

  public DuplicateAction getDuplicateAction() {
    if (duplicateAction == null) {
      duplicateAction = ActionFactory.getInstance().createDuplicateAction(plugInPort);
    }
    return duplicateAction;
  }

  public EditSelectionAction getEditSelectionAction() {
    if (editSelectionAction == null) {
      editSelectionAction = ActionFactory.getInstance().createEditSelectionAction(plugInPort);
    }
    return editSelectionAction;
  }

  public DeleteSelectionAction getDeleteSelectionAction() {
    if (deleteSelectionAction == null) {
      deleteSelectionAction = ActionFactory.getInstance().createDeleteSelectionAction(plugInPort);
    }
    return deleteSelectionAction;
  }

  public GroupAction getGroupAction() {
    if (groupAction == null) {
      groupAction = ActionFactory.getInstance().createGroupAction(plugInPort);
    }
    return groupAction;
  }

  public UngroupAction getUngroupAction() {
    if (ungroupAction == null) {
      ungroupAction = ActionFactory.getInstance().createUngroupAction(plugInPort);
    }
    return ungroupAction;
  }

  public SendToBackAction getSendToBackAction() {
    if (sendToBackAction == null) {
      sendToBackAction = ActionFactory.getInstance().createSendToBackAction(plugInPort);
    }
    return sendToBackAction;
  }

  public BringToFrontAction getBringToFrontAction() {
    if (bringToFrontAction == null) {
      bringToFrontAction = ActionFactory.getInstance().createBringToFrontAction(plugInPort);
    }
    return bringToFrontAction;
  }

  public NudgeAction getNudgeAction() {
    if (nudgeAction == null) {
      nudgeAction = ActionFactory.getInstance().createNudgeAction(plugInPort);
    }
    return nudgeAction;
  }

  public RenumberAction getRenumberXAxisAction() {
    if (renumberXAxisAction == null) {
      renumberXAxisAction = ActionFactory.getInstance().createRenumberAction(plugInPort, true);
    }
    return renumberXAxisAction;
  }

  public RenumberAction getRenumberYAxisAction() {
    if (renumberYAxisAction == null) {
      renumberYAxisAction = ActionFactory.getInstance().createRenumberAction(plugInPort, false);
    }
    return renumberYAxisAction;
  }

  public ExpandSelectionAction getExpandSelectionAllAction() {
    if (expandSelectionAllAction == null) {
      expandSelectionAllAction = ActionFactory.getInstance().createExpandSelectionAction(plugInPort, ExpansionMode.ALL);
    }
    return expandSelectionAllAction;
  }

  public ExpandSelectionAction getExpandSelectionImmediateAction() {
    if (expandSelectionImmediateAction == null) {
      expandSelectionImmediateAction =
          ActionFactory.getInstance().createExpandSelectionAction(plugInPort, ExpansionMode.IMMEDIATE);
    }
    return expandSelectionImmediateAction;
  }

  public ExpandSelectionAction getExpandSelectionSameTypeAction() {
    if (expandSelectionSameTypeAction == null) {
      expandSelectionSameTypeAction =
          ActionFactory.getInstance().createExpandSelectionAction(plugInPort, ExpansionMode.SAME_TYPE);
    }
    return expandSelectionSameTypeAction;
  }

  public SaveAsTemplateAction getSaveAsTemplateAction() {
    if (saveAsTemplateAction == null) {
      saveAsTemplateAction = ActionFactory.getInstance().createSaveAsTemplateAction(plugInPort);
    }
    return saveAsTemplateAction;
  }

  public SaveAsBlockAction getSaveAsBlockAction() {
    if (saveAsBlockAction == null) {
      saveAsBlockAction = ActionFactory.getInstance().createSaveAsBlockAction(plugInPort);
    }
    return saveAsBlockAction;
  }

  public RotateSelectionAction getRotateClockwiseAction() {
    if (rotateClockwiseAction == null) {
      rotateClockwiseAction = ActionFactory.getInstance().createRotateSelectionAction(plugInPort, 1);
    }
    return rotateClockwiseAction;
  }

  public RotateSelectionAction getRotateCounterclockwiseAction() {
    if (rotateCounterClockwiseAction == null) {
      rotateCounterClockwiseAction = ActionFactory.getInstance().createRotateSelectionAction(plugInPort, -1);
    }
    return rotateCounterClockwiseAction;
  }

  public MirrorSelectionAction getMirrorHorizontallyAction() {
    if (mirrorHorizontallyAction == null) {
      mirrorHorizontallyAction =
          ActionFactory.getInstance().createMirrorSelectionAction(plugInPort, IComponentTransformer.HORIZONTAL);
    }
    return mirrorHorizontallyAction;
  }

  public MirrorSelectionAction getMirrorVerticallyAction() {
    if (mirrorVerticallyAction == null) {
      mirrorVerticallyAction =
          ActionFactory.getInstance().createMirrorSelectionAction(plugInPort, IComponentTransformer.VERTICAL);
    }
    return mirrorVerticallyAction;
  }
  
  public FindAction getFindAction() {
    if (findAction == null)
      findAction = ActionFactory.getInstance().createFindAction(plugInPort, swingUI);
    return findAction;
  }
  
  public FlexibleLeadsAction getFlexibleLeadsAction() {
    if (flexibleLeadsAction == null)
      flexibleLeadsAction = ActionFactory.getInstance().createFlexibleLeadsAction(plugInPort);
    return flexibleLeadsAction;
  }

  public AlignSelectionAction getAlignAction(AlignmentMode mode) {
    return alignActions.computeIfAbsent(mode,
        m -> ActionFactory.getInstance().createAlignSelectionAction(plugInPort, m));
  }

  public DistributeSelectionAction getDistributeAction(DistributionMode mode) {
    return distributeActions.computeIfAbsent(mode,
        m -> ActionFactory.getInstance().createDistributeSelectionAction(plugInPort, m));
  }

  @Override
  public void connect(IPlugInPort plugInPort) {
    this.plugInPort = plugInPort;

    ActionFactory actionFactory = ActionFactory.getInstance();

    // the undo and redo actions come from the framework with its own icons
    Action undoAction = undoHandler.getUndoAction();
    Action redoAction = undoHandler.getRedoAction();
    undoAction.putValue(Action.SMALL_ICON, IconLoader.Undo2.getIcon());
    redoAction.putValue(Action.SMALL_ICON, IconLoader.Redo2.getIcon());
    swingUI.injectMenuAction(undoAction, EDIT_TITLE);
    swingUI.injectMenuAction(redoAction, EDIT_TITLE);
    swingUI.injectMenuAction(null, EDIT_TITLE);
    swingUI.injectMenuAction(getCutAction(), EDIT_TITLE);
    swingUI.injectMenuAction(getCopyAction(), EDIT_TITLE);
    swingUI.injectMenuAction(getPasteAction(), EDIT_TITLE);
    swingUI.injectMenuAction(getDuplicateAction(), EDIT_TITLE);
    swingUI.injectMenuAction(null, EDIT_TITLE);
    swingUI.injectMenuAction(getFindAction(), EDIT_TITLE);
    swingUI.injectMenuAction(actionFactory.createSelectAllAction(plugInPort), EDIT_TITLE);
    swingUI.injectMenuAction(getEditSelectionAction(), EDIT_TITLE);
    swingUI.injectMenuAction(getDeleteSelectionAction(), EDIT_TITLE);
    swingUI.injectSubmenu(TRANSFORM_TITLE, IconLoader.WandSparkles.getIcon(), EDIT_TITLE);
    swingUI.injectMenuAction(getRotateClockwiseAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(getRotateCounterclockwiseAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(null, TRANSFORM_TITLE);
    swingUI.injectMenuAction(getMirrorHorizontallyAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(getMirrorVerticallyAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(null, TRANSFORM_TITLE);
    swingUI.injectMenuAction(getNudgeAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(null, TRANSFORM_TITLE);
    swingUI.injectMenuAction(getSendToBackAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(getBringToFrontAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(null, TRANSFORM_TITLE);
    swingUI.injectMenuAction(getGroupAction(), TRANSFORM_TITLE);
    swingUI.injectMenuAction(getUngroupAction(), TRANSFORM_TITLE);
    swingUI.injectSubmenu(ALIGN_TITLE, IconLoader.AlignStartVertical.getIcon(), EDIT_TITLE);
    for (AlignmentMode mode : AlignmentMode.values()) {
      swingUI.injectMenuAction(getAlignAction(mode), ALIGN_TITLE);
    }
    swingUI.injectMenuAction(null, ALIGN_TITLE);
    for (DistributionMode mode : DistributionMode.values()) {
      swingUI.injectMenuAction(getDistributeAction(mode), ALIGN_TITLE);
    }
    swingUI.injectMenuAction(null, EDIT_TITLE);
    // swingUI.injectMenuAction(getSaveAsTemplateAction(), EDIT_TITLE);
    swingUI.injectSubmenu(RENUMBER_TITLE, IconLoader.ArrowUpDown.getIcon(), EDIT_TITLE);
    swingUI.injectMenuAction(getRenumberXAxisAction(), RENUMBER_TITLE);
    swingUI.injectMenuAction(getRenumberYAxisAction(), RENUMBER_TITLE);
    swingUI.injectSubmenu(EXPAND_TITLE, IconLoader.GitBranchPlus.getIcon(), EDIT_TITLE);
    swingUI.injectMenuAction(getExpandSelectionAllAction(), EXPAND_TITLE);
    swingUI.injectMenuAction(getExpandSelectionImmediateAction(), EXPAND_TITLE);
    swingUI.injectMenuAction(getExpandSelectionSameTypeAction(), EXPAND_TITLE);
    swingUI.injectMenuAction(null, EDIT_TITLE);
    swingUI.injectMenuAction(getFlexibleLeadsAction(), EDIT_TITLE);
    swingUI.injectMenuAction(null, EDIT_TITLE);
    swingUI.injectMenuAction(actionFactory.createEditProjectAction(plugInPort), EDIT_TITLE);    

    refreshActions();
  }

  @Override
  public EnumSet<EventType> getSubscribedEventTypes() {
    return EnumSet.of(EventType.SELECTION_CHANGED, EventType.SLOT_CHANGED, EventType.PROJECT_MODIFIED,
        EventType.PROJECT_LOADED);
  }

  @SuppressWarnings("incomplete-switch")
  @Override
  public void processMessage(EventType eventType, Object... params) {
    switch (eventType) {
      case SELECTION_CHANGED:
      case SLOT_CHANGED:
        refreshActions();
        break;
      case PROJECT_MODIFIED:
        undoHandler.stateChanged((Project) params[0], ((Project) params[1]).clone(), (String) params[2]);
        break;
      case PROJECT_LOADED:
        if ((Boolean) params[1])
          undoHandler.reset();
        break;
    }
  }

  private void refreshActions() {
    boolean enabled = !plugInPort.getSelectedComponents().isEmpty();
    getCutAction().setEnabled(enabled);
    getCopyAction().setEnabled(enabled);
    getDuplicateAction().setEnabled(enabled);
    try {
      getPasteAction().setEnabled(clipboard.isDataFlavorAvailable(ComponentTransferable.listFlavor));
    } catch (Exception e) {
      getPasteAction().setEnabled(false);
    }
    getEditSelectionAction().setEnabled(enabled);
    getDeleteSelectionAction().setEnabled(enabled);
    getGroupAction().setEnabled(enabled);
    getExpandSelectionAllAction().setEnabled(enabled);
    getExpandSelectionImmediateAction().setEnabled(enabled);
    getExpandSelectionSameTypeAction().setEnabled(enabled);
    getNudgeAction().setEnabled(enabled);
    getUngroupAction().setEnabled(enabled);
    getSendToBackAction().setEnabled(enabled);
    getBringToFrontAction().setEnabled(enabled);
    boolean canRotate = enabled || plugInPort.getNewComponentTypeSlot() != null;
    getRotateClockwiseAction().setEnabled(canRotate);
    getRotateCounterclockwiseAction().setEnabled(canRotate);
    getMirrorHorizontallyAction().setEnabled(enabled);
    getMirrorVerticallyAction().setEnabled(enabled);
    getSaveAsTemplateAction().setEnabled(enabled);
    getSaveAsBlockAction().setEnabled(enabled);
    getFlexibleLeadsAction().setEnabled(enabled);
    int unitCount = enabled ? plugInPort.getSelectionUnitCount() : 0;
    for (AlignmentMode mode : AlignmentMode.values()) {
      getAlignAction(mode).setEnabled(unitCount >= AlignmentManager.MIN_ALIGN_UNITS);
    }
    for (DistributionMode mode : DistributionMode.values()) {
      getDistributeAction(mode).setEnabled(unitCount >= AlignmentManager.MIN_DISTRIBUTE_UNITS);
    }
  }

  // ClipboardOwner

  @Override
  public void lostOwnership(Clipboard clipboard, Transferable contents) {
    refreshActions();
  }
}
